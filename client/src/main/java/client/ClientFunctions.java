package client;

import chess.*;
import com.google.gson.Gson;
import model.*;
import ui.EscapeSequences;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Scanner;

public class ClientFunctions implements EventObserver{

    Scanner scanner = new Scanner(System.in);
    ServerFacade facade = new ServerFacade("http://localhost:8080");
    WebSocketFacade wsFacade = new WebSocketFacade("http://localhost:8080", this);
    boolean isSignedIn = false;
    boolean isInGame = false;
    String auToken = null;
    ListGamesResult gameList;
    Integer gameId = 0;
    ChessGame.TeamColor color = ChessGame.TeamColor.WHITE;
    ChessGame game = new ChessGame();
    boolean isResigning = false;

    public void run() {
        System.out.println(" Welcome to the chess. Sign in to start.");

        var result = "";
        while (!result.equals("quit")) {
            String line = scanner.nextLine();

            try {
                result = eval(line);
                System.out.print(result);
            } catch (Throwable e) {
                String msg = e.getMessage();
                System.out.print(msg+"\n");
            }
        }
        System.out.println();
    }

    public String eval(String input) {
        //try {
        String[] tokens = input.toLowerCase().split(" ");
        String cmd = (tokens.length > 0) ? tokens[0] : "help";
        if(!isSignedIn) {
            return switch (cmd) {
                case "register" -> {
                    if(tokens.length == 4) {
                        yield register(tokens[1], tokens[2], tokens[3]);
                    }else{
                        yield "To register please give username, password, and email\n";
                    }
                }
                case "login" -> {
                    if(tokens.length == 3) {
                        yield login(tokens[1], tokens[2]);
                    }else{
                        yield "To login please give username and password\n";
                    }
                }
                case "help" -> help();
                case "quit" -> "quit";
                default -> "Invalid input. Please type 'help' for list of inputs \n";
            };
        }  else if (isInGame && isResigning) {
            return switch (cmd){
                case "yes" -> resignFromGame();
                case "no" ->{
                    isResigning = false;
                    yield "Canceled resignation\n";
                }
                default -> {
                    yield "please enter yes or no\n";
                }
            };
        }else if(isInGame){
            return switch (cmd){
               case "move" -> {
                   if (tokens.length == 3) {
                      yield makeMove(tokens[1], tokens[2], null);
                   } else if(tokens.length == 4){
                       yield makeMove(tokens[1], tokens[2], tokens[3]);
                   }
                   else{
                       yield "Please write move as starting ending positions\n" +
                               "In case of pawn promotion, please include promotion piece type\n";
                   }
               }
               case "highlight" -> {
                   if (tokens.length == 2) {yield highLightMoves(tokens[1]);}
                   else {
                       yield "Please include the piece to highlight\n";
                   }
               }
               case "redraw" -> redrawBoard();
               case "leave" -> leaveGame();
               case "resign" -> {
                   isResigning = true;
                   yield "Are you sure you want to resign?\n";
               }
               case "help"->help();
               default -> "Invalid input. Please type 'help' for list of inputs\n";

            };
        } else { //logged in, not in game
            return switch (cmd) {
                case "logout"-> logout();
                case "list" -> listGames();
                case "create" -> {
                    if(tokens.length ==2) {
                        yield createGame(tokens[1]);
                    }else{
                        yield "Please give the game name\n";
                    }
                }
                case "join" -> {
                    if (tokens.length == 3) {
                        yield joinGame(tokens[1], tokens[2]);
                    }else{
                        yield "Please give the name then the game id\n";
                    }
                }
                case "help" -> help();
                case "observe" -> {
                    if (tokens.length == 2) {
                        yield joinAsObserver(tokens[1]);
                    } else{
                        yield "Please give game id\n";
                    }
                }
                default -> "Invalid input. Please type 'help' for list of inputs \n";
            };
        }
    }

    //help
    public String help(){
        //gives list of commands
        String printMessage;
        if(isSignedIn){
            if(isInGame){
                printMessage = """
                    Options:\s
                    - move - please type chess move as starting, ending position\s
                    - highlight - please provide the position of the piece you want the moves for\s
                    - redraw - redraws the board\s
                    - resign - forfeit the game \s
                    - leave - abandons game for another player to join\s
                    """;
            }else {
                printMessage = """
                        Options:\s
                        - logout\s
                        - list\s
                        - create - please include the game name\s
                        - join - please include which color to join as and the game id \s
                        - observe\s
                        """;
            }
        } else {
            printMessage = """
                    Options:\s
                    - register - please include username password and email\s
                    - login - please include username and password\s
                    - quit\s
                    """;
        }
        return printMessage;
    }


    //register
    public String register(String username, String password, String email){
        UserData registerData = new UserData(username, password, email);
        AuthData signedInData;
        signedInData = facade.registerFacade(registerData);
        auToken = signedInData.authToken();

        isSignedIn = true;

        return String.format("%s registered\n", signedInData.username());
    }

    //login
    public String login(String username, String password){
        UserData loginData = new UserData(username, password, null);
        AuthData signedInData;
        signedInData = facade.loginFacade(loginData);
        auToken = signedInData.authToken();

        isSignedIn = true;

        return String.format("%s logged in \n", signedInData.username());
    }

    //logout
    public String logout(){
        facade.logoutFacade(new AuthData(auToken, null));
        isSignedIn = false;
        auToken = null;

        return "Successfully logged out\n";
    }

    //create game
    public String createGame(String gameName){
        CreateGameRequest passingVals = new CreateGameRequest(auToken, gameName);
        GameData createdGame = facade.createGameFacade(passingVals);

        return String.format("Game created with id %d\n",  createdGame.gameID());
    }

    //list games
    public String listGames(){
        String printList = "";
        AuthData passingVals = new AuthData(auToken, null);
        gameList = facade.gameListFacade(passingVals);
        for(GameData game: gameList.games()){
            printList += String.format("%d. Game Name: %s, White: %s, Black: %s \n", game.gameID(), game.gameName(),
                    game.whiteUsername(), game.blackUsername());
        }

        return "games:\n"+ printList;
    }

    //join game
    public String joinGame(String joinColor, String gameID){
        try {
            gameId = Integer.valueOf(gameID);
        } catch (NumberFormatException e) {
            throw new RuntimeException("Game Id must be a number");
        }
        gameList = facade.gameListFacade(new AuthData(auToken, null));
        if((gameList.games().size()>= gameId) &&(gameId>0)){
            if (joinColor.equalsIgnoreCase("black")){
                color = ChessGame.TeamColor.BLACK;
            } else if (joinColor.equalsIgnoreCase("white")) {
                color = ChessGame.TeamColor.WHITE;
            } else {
                return "Team color can only be black or white\n";
            }

            JoinRequest joinReq = new JoinRequest(color, gameId);
            facade.joinFacade(joinReq,auToken);

            //get game and print it //call facade here for game print instead
            wsFacade.joinGamePool(gameId,auToken);
            ChessGame joinedGame = gameList.games().get(gameId-1).game();
            //printGame(joinedGame, color);

            isInGame = true;
            return "Joined game as "+joinColor+"\n";
        }else{
            return "Game does not exist\n";
        }

    }

    //observe game
    public String joinAsObserver(String gameID){

        try {
            gameId = Integer.valueOf(gameID);
        } catch (NumberFormatException e) {
            throw new RuntimeException("Game Id must be a number");
        }
        gameList = facade.gameListFacade(new AuthData(auToken, null));
        if((gameList.games().size()>= gameId)&&(gameId>0)) {
            //call facade here for game print instead
            ChessGame joinedGame = gameList.games().get(gameId - 1).game();
            //printGame(joinedGame, ChessGame.TeamColor.WHITE);
            wsFacade.joinGamePool(gameId,auToken);
            isInGame = true;
            return "Joined game as observer\n";
        }else{
            return "Game does not exist\n";
        }
    }

    //redraw board
    public String redrawBoard(){
        printGame(gameList.games().get(gameId-1).game(), color, null);
        return "";
    }

    //highlight moves
    public String highLightMoves(String piecePosition){
        //use ChessGame's validMoves to highlight moves a piece can make
        //observers can do also this
        Collection<ChessMove> possibleList = game.validMoves(stringToPositionConverter(piecePosition));
        Collection<ChessPosition> endPosList = new ArrayList<>();
        for(ChessMove move: possibleList){
            endPosList.add(move.getStartPosition()); //start positions should all be the same
            endPosList.add(move.getEndPosition());
        }
        printGame(game, color, endPosList);

        return " ";
    }


    public static void printGame(ChessGame game, ChessGame.TeamColor colorPOV, Collection<ChessPosition> potentialMoveList){
        ChessBoard board = game.getBoard();
        int startValRows;
        int endValRows;
        int iteratorRows;
        int startValCols;
        int endValCols;
        int iteratorCols;
        String letterLabel;
        if (colorPOV== ChessGame.TeamColor.WHITE) {
            startValRows= 8;
            endValRows = 0;
            iteratorRows = -1;
            startValCols = 1;
            endValCols = 9;
            iteratorCols = 1;
            letterLabel = "  A   B   C   D   E   F   G   H  ";
        } else {
            startValRows = 1;
            endValRows = 9;
            iteratorRows = 1;
            startValCols= 8;
            endValCols = 0;
            iteratorCols = -1;
            letterLabel = "  H   G   F   E   D   C   B   A  ";
        }

        System.out.println(letterLabel);
        for (int row = startValRows; row != endValRows; row+= iteratorRows) {
            System.out.print((row) + " ");
            for (int col = startValCols; col != endValCols; col+= iteratorCols) {

                ChessPosition endTest = new ChessPosition(row,col);
                boolean isPos = isMovePossible(row, col, potentialMoveList);
                if (isPos){
                    System.out.print(EscapeSequences.SET_BG_COLOR_YELLOW);
                }else if ((row + col) % 2 == 0) { // colors

                    System.out.print(EscapeSequences.SET_BG_COLOR_DARK_GREEN);
                } else {

                    System.out.print(EscapeSequences.SET_BG_COLOR_DARK_GREY);
                }

                ChessPiece squarePiece = board.getPiece(endTest);
                if (squarePiece == null){
                    System.out.print(EscapeSequences.EMPTY);
                }else if(squarePiece.getTeamColor() == ChessGame.TeamColor.BLACK){
                    switch (squarePiece.getPieceType()){
                        case ROOK -> System.out.print(EscapeSequences.BLACK_ROOK);
                        case KNIGHT -> System.out.print(EscapeSequences.BLACK_KNIGHT);
                        case BISHOP -> System.out.print(EscapeSequences.BLACK_BISHOP);
                        case KING -> System.out.print(EscapeSequences.BLACK_KING);
                        case QUEEN -> System.out.print(EscapeSequences.BLACK_QUEEN);
                        case PAWN -> System.out.print(EscapeSequences.BLACK_PAWN);
                    }
                }else{
                    switch (squarePiece.getPieceType()){
                        case ROOK -> System.out.print(EscapeSequences.WHITE_ROOK);
                        case KNIGHT -> System.out.print(EscapeSequences.WHITE_KNIGHT);
                        case BISHOP -> System.out.print(EscapeSequences.WHITE_BISHOP);
                        case KING -> System.out.print(EscapeSequences.WHITE_KING);
                        case QUEEN -> System.out.print(EscapeSequences.WHITE_QUEEN);
                        case PAWN -> System.out.print(EscapeSequences.WHITE_PAWN);
                    }
                }
                System.out.print("\u001b[0m"); //reset
            }
            System.out.print(" "+(row));
            System.out.println();
        }
        System.out.println(letterLabel);

    }

    public static boolean isMovePossible(int row, int col, Collection<ChessPosition> posList){
        if(posList == null){
            return false;
        }

        boolean isPos = false;
        for(ChessPosition pos: posList){
            if (pos.getRow() == row && pos.getColumn() == col) {
                isPos = true;
                break;
            }
        }

        return isPos;
    }


    //make move
    public String makeMove(String startpos, String endpos, String promo){
        //call ChessGame's makeMove and pass update through db
        //check observer isn't trying to make a move

        if (!(isValidMoveInput(startpos) && isValidMoveInput(endpos))){
            return "Please write column letter then row number\n";
        }


        ChessPosition startingPos = stringToPositionConverter(startpos);
        ChessPosition endingPos = stringToPositionConverter(endpos);
        ChessPiece promoPiece;
        switch (promo){
            case "rook"->{
                promoPiece = new ChessPiece(color, ChessPiece.PieceType.ROOK);
                ChessMove toBeMade = new ChessMove(startingPos, endingPos, promoPiece.getPieceType());
                wsFacade.makeMove(gameId,auToken,toBeMade);
            }
            case "knight"->{
                promoPiece = new ChessPiece(color, ChessPiece.PieceType.KNIGHT);
                ChessMove toBeMade = new ChessMove(startingPos, endingPos, promoPiece.getPieceType());
                wsFacade.makeMove(gameId,auToken,toBeMade);

            }
            case "queen"->{
                promoPiece = new ChessPiece(color, ChessPiece.PieceType.QUEEN);
                ChessMove toBeMade = new ChessMove(startingPos, endingPos, promoPiece.getPieceType());
                wsFacade.makeMove(gameId,auToken,toBeMade);

            }
            case "bishop"-> {
                promoPiece = new ChessPiece(color, ChessPiece.PieceType.BISHOP);
                ChessMove toBeMade = new ChessMove(startingPos, endingPos, promoPiece.getPieceType());
                wsFacade.makeMove(gameId,auToken,toBeMade);

            }
            case null -> {
                ChessMove toBeMade = new ChessMove(startingPos, endingPos, null);
                wsFacade.makeMove(gameId,auToken,toBeMade);
            }
            default -> {
                return "Please write move as starting ending positions\n" +
                        "In case of pawn promotion, please include promotion piece type\n";
            }
        }

        return " ";
    }


    //leave game
    public String leaveGame(){
        wsFacade.leaveGamePool(gameId,auToken);

        isInGame = false;
        return "Game abandoned\n";
    }

    //resign
    public String resignFromGame(){
        wsFacade.resignFromGame(gameId,auToken);

        isInGame = false;
        return "You resigned\n";
    }

    public ChessPosition stringToPositionConverter(String stringpos){
        char colInput = stringpos.toLowerCase().charAt(0);
        int col = colInput - 'a' + 1;
        char rowChar = stringpos.charAt(1);

        int row = Character.getNumericValue(rowChar);

        return new ChessPosition(row, col);
    }

    public boolean isValidMoveInput(String move){
        boolean isValid = true;
        char r = move.toLowerCase().charAt(0);
        char c = move.toLowerCase().charAt(1);
        if (!(Character.isAlphabetic(r) && Character.isDigit(c))){
            isValid = false;
        }
        return isValid;
    }



    @Override
    public void handleEvent(ServerMessage message, String msg) {
        switch (message.getServerMessageType()) {
            case NOTIFICATION -> {
                NotificationMessage notificationMessage = new Gson().fromJson(msg, NotificationMessage.class);
                System.out.print(notificationMessage.message + "\n");
            }
            case LOAD_GAME -> {
                LoadGameMessage loadGameMessage = new Gson().fromJson(msg, LoadGameMessage.class);
                game = loadGameMessage.game;
                printGame(loadGameMessage.game, color, null);
            }
            case ERROR -> {
                ErrorMessage erMessage = new Gson().fromJson(msg, ErrorMessage.class);
                System.out.print(erMessage.errorMessage + "\n");
            }
        }
    }
}
