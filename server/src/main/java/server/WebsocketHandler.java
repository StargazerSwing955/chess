package server;

import chess.ChessGame;
import com.google.gson.Gson;
import dataaccess.DataAccessAuth;
import dataaccess.DataAccessGames;
import exceptions.FailedToConnectException;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsCloseHandler;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsConnectHandler;
import io.javalin.websocket.WsMessageContext;
import io.javalin.websocket.WsMessageHandler;
import model.AuthData;
import model.GameData;
import org.eclipse.jetty.websocket.api.Session;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


public class WebsocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler{

    private final DataAccessAuth authDAO;
    private final DataAccessGames gameDAO;
    private final Map<Integer, ArrayList<Session>> playerPool = new HashMap<>(); //gameId, playerSessions

    public WebsocketHandler(DataAccessAuth authDAO, DataAccessGames gameDAO) {
        this.authDAO = authDAO;
        this.gameDAO = gameDAO;
    }

    @Override
    public void handleConnect(WsConnectContext ctx) {
        System.out.println("Websocket connected");
        ctx.enableAutomaticPings();
    }

    @Override
    public void handleMessage(WsMessageContext ctx) {
        UserGameCommand command = new Gson().fromJson(ctx.message(), UserGameCommand.class);

        switch (command.getCommandType()){

            case CONNECT -> { //makes connection for player and observer
                Session connection = ctx.session;
                try {
                   AuthData userDoesExist = authDAO.getAuthData(command.getAuthToken());
                   if(userDoesExist == null){
                       throw new NullPointerException();
                   }
                   try {
                       GameData gameDoesExist = gameDAO.giveGame(command.getGameID());

                       if (playerPool.get(gameDoesExist.gameID()) == null) {
                           playerPool.put(gameDoesExist.gameID(), new ArrayList<>(List.of(connection)));
                       } else {
                           ArrayList<Session> pool = playerPool.get(gameDoesExist.gameID());
                           pool.add(connection);
                       }
                       //sends LOAD_GAME to client who made request
                       LoadGameMessage joinedMessage = new LoadGameMessage(gameDoesExist.game());
                       sendToOne(connection, joinedMessage);

                       //tells everyone else in pool that someone joined

                       NotificationMessage connectedMessage = new NotificationMessage(
                               String.format("%s connected to game", userDoesExist.username()));

                       broadcastTo(playerPool.get(gameDoesExist.gameID()), connection, connectedMessage);
                   } catch (FailedToConnectException | NullPointerException e) {
                       ErrorMessage handleMsg = new ErrorMessage("Could not complete request, no game exists");
                       sendToOne(connection, handleMsg);
                   }

                } catch (FailedToConnectException | NullPointerException e) {
                    ErrorMessage handleMsg = new ErrorMessage("Could not complete request, invalid user");
                    sendToOne(connection, handleMsg);
                    return;
                }

            }

            case MAKE_MOVE -> { //makes move and updates for everyone
                Session connection = ctx.session;

                try {
                    AuthData userDoesExist = authDAO.getAuthData(command.getAuthToken());
                    if(userDoesExist == null){
                        throw new NullPointerException();
                    }

                    try {
                        GameData gameDoesExist = gameDAO.giveGame(command.getGameID());
                        if (!userDoesExist.username().equals(gameDoesExist.whiteUsername())&&
                                !userDoesExist.username().equals(gameDoesExist.blackUsername())){
                            ErrorMessage notPlayerError = new ErrorMessage("Only players can perform this action");
                            sendToOne(connection, notPlayerError);
                            return;
                        }

                        //check move is valid //alphabetic to numeric move coding


                        //game is updated with move made


                        //send LOAD_GAME to everyone


                        //send Notification to all but sender that move was made

                        //if game over, send Notification to all but sender
                        if(gameDoesExist.game().isGameOver){
                            NotificationMessage connectedMessage = new NotificationMessage(String.format("%s has won. %s is over",
                                    userDoesExist.username(), gameDoesExist.gameName()));
                            broadcastTo(playerPool.get(gameDoesExist.gameID()), null, connectedMessage);
                        }

                    } catch (FailedToConnectException | NullPointerException e) {
                        ErrorMessage handleMsg = new ErrorMessage("Could not complete request, no game exists");
                        sendToOne(connection, handleMsg);
                    }
                } catch (FailedToConnectException | NullPointerException e) {
                    ErrorMessage handleMsg = new ErrorMessage("Could not complete request, invalid user");
                    sendToOne(connection, handleMsg);
                    return;
                }
            }
            case LEAVE -> { //removes player from connection pool (and game)
                Session connection = ctx.session;
                //remove sender from pool
                try {
                    AuthData userDoesExist = authDAO.getAuthData(command.getAuthToken());
                    if(userDoesExist == null){
                        throw new NullPointerException();
                    }

                    try {
                        GameData gameDoesExist = gameDAO.giveGame(command.getGameID());

                        if (playerPool.get(gameDoesExist.gameID()) == null) {
                            throw new NullPointerException();
                        } else {
                            // if player, use dao's join to remove
                            if (userDoesExist.username().equals(gameDoesExist.whiteUsername())){
                                gameDAO.joinGame(ChessGame.TeamColor.WHITE,null,gameDoesExist.gameID());
                            } else if (userDoesExist.username().equals(gameDoesExist.blackUsername())){
                                gameDAO.joinGame(ChessGame.TeamColor.BLACK,null,gameDoesExist.gameID());
                            }

                            ArrayList<Session> pool = playerPool.get(gameDoesExist.gameID());
                            pool.remove(connection);
                        }
                        //send everyone left Notification that they were removed
                        NotificationMessage connectedMessage = new NotificationMessage(
                                String.format("%s left the game", userDoesExist.username()));

                        broadcastTo(playerPool.get(gameDoesExist.gameID()), null, connectedMessage);

                    } catch (FailedToConnectException | NullPointerException e) {
                        ErrorMessage handleMsg = new ErrorMessage("Could not complete request, no game exists");
                        sendToOne(connection, handleMsg);
                    }
                } catch (FailedToConnectException | NullPointerException e) {
                    ErrorMessage handleMsg = new ErrorMessage("Could not complete request, invalid user");
                    sendToOne(connection, handleMsg);
                    return;
                }
            }
            case RESIGN -> { //sets game in completed state
                Session connection = ctx.session;
                try {
                    AuthData userDoesExist = authDAO.getAuthData(command.getAuthToken());
                    if(userDoesExist == null){
                        throw new NullPointerException();
                    }

                    try {
                        GameData gameDoesExist = gameDAO.giveGame(command.getGameID());
                        if (!userDoesExist.username().equals(gameDoesExist.whiteUsername())&&
                                !userDoesExist.username().equals(gameDoesExist.blackUsername())){
                            ErrorMessage notPlayerError = new ErrorMessage("Only players can perform this action");
                            sendToOne(connection, notPlayerError);
                            return;
                        }
                        //set game as complete
                        //run chess resign and then push to update board?
                        gameDoesExist.game().resignGame();
                        gameDAO.updateGame(gameDoesExist);

                        //send Notification to everyone that game is over
                        NotificationMessage connectedMessage = new NotificationMessage(String.format("%s has resigned. %s is over",
                                userDoesExist.username(), gameDoesExist.gameName()));
                        broadcastTo(playerPool.get(gameDoesExist.gameID()), null, connectedMessage);

                    } catch (FailedToConnectException | NullPointerException e) {
                        ErrorMessage handleMsg = new ErrorMessage("Could not complete request, no game exists");
                        sendToOne(connection, handleMsg);
                    }
                } catch (FailedToConnectException | NullPointerException e) {
                    ErrorMessage handleMsg = new ErrorMessage("Could not complete request, invalid user");
                    sendToOne(connection, handleMsg);
                    return;
                }

            }

        }
    }

    @Override
    public void handleClose(WsCloseContext ctx) {
        System.out.println("Websocket closed");
    }

    public void broadcastTo(List<Session> connectedPlayers, Session excludeFrom, ServerMessage msg){
        List<Session> temp = new ArrayList<>(connectedPlayers);
        for (Session s : temp) {
                if (s.equals(excludeFrom)) {
                    continue;
                }
                if (!s.isOpen()) {
                    connectedPlayers.remove(s);
                    continue;
                }
                try {
                    s.getRemote().sendString(new Gson().toJson(msg));
                } catch (IOException ex) {
                    connectedPlayers.remove(s);
                }
            }

    }

    public void sendToOne(Session connection, ServerMessage msg){
        try {
            connection.getRemote().sendString(new Gson().toJson(msg));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }


}
