package websocket.messages;

import chess.ChessGame;

public class LoadGameMessage extends ServerMessage{
    public ChessGame game;

    public LoadGameMessage(ChessGame updatedGame) {
        super(ServerMessageType.LOAD_GAME);

        game = updatedGame;

    }
}
