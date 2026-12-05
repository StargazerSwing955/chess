package client;

import chess.ChessGame;
import chess.ChessMove;
import com.google.gson.Gson;
import jakarta.websocket.*;
import model.AuthData;
import websocket.commands.MakeMoveCommand;
import websocket.commands.UserGameCommand;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;

public class WebSocketFacade extends Endpoint {

    private final Session session;

    public WebSocketFacade(String url, EventObserver eventObserver) throws RuntimeException {
        try {
            url = url.replace("http", "ws");
            URI socketURI = new URI(url + "/ws");
            //this.notificationObserver = notificationObserver;

            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            this.session = container.connectToServer(this, socketURI);

            // Set incoming message handler
            this.session.addMessageHandler(String.class, message -> {
                ServerMessage notification = new Gson().fromJson(message, ServerMessage.class);
                eventObserver.handleEvent(notification, message);
            });
        } catch (DeploymentException | IOException | URISyntaxException ex) {
            throw new RuntimeException(ex.getMessage());
        }
    }

    @Override //don't need to edit, just need to have
    public void onOpen(Session session, EndpointConfig endpointConfig) {
    }

    //joinGame (send connect msg)
    public void joinGamePool(Integer gameId, String authToken){
        String command = new Gson().toJson(new UserGameCommand(UserGameCommand.CommandType.CONNECT,
                authToken, gameId));
        try {
            session.getBasicRemote().sendText(command);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

    }

    //make move (convert to ChessMove)
    public void makeMove(Integer gameId, String authToken, ChessMove move){
        String command = new Gson().toJson(new MakeMoveCommand(authToken, gameId, move));

        try {
            session.getBasicRemote().sendText(command);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }


    //leave game
    public void leaveGamePool(Integer gameId, String authToken){
        String command = new Gson().toJson(new UserGameCommand(UserGameCommand.CommandType.LEAVE,
                authToken, gameId));
        try {
            session.getBasicRemote().sendText(command);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }


    //resign
    public void resignFromGame(Integer gameId, String authToken){
        String command = new Gson().toJson(new UserGameCommand(UserGameCommand.CommandType.RESIGN,
                authToken, gameId));
        try {
            session.getBasicRemote().sendText(command);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }


    }
