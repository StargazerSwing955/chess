package websocket.commands;

import chess.ChessMove;

public class MakeMoveCommand extends UserGameCommand{

    ChessMove move;

    public MakeMoveCommand(String authToken, Integer gameID, ChessMove moveToMake) {
        super(CommandType.MAKE_MOVE, authToken, gameID);
        move = moveToMake;
    }

    public ChessMove getMove() {
        return move;
    };


}
