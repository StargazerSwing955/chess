package server;

import com.google.gson.Gson;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsCloseHandler;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsConnectHandler;
import io.javalin.websocket.WsMessageContext;
import io.javalin.websocket.WsMessageHandler;
import model.UserData;
import org.eclipse.jetty.websocket.api.Session;
import websocket.commands.UserGameCommand;
import websocket.messages.LoadGameMessage;

import java.sql.Connection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


public class WebsocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler{

    Map playerPool = new HashMap<Integer, List<Session>>();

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

                //sends LOAD_GAME to client who made request

                //tells everyone else in pool that someone joined

            }
            case MAKE_MOVE -> { //makes move and updates for everyone
                //check move is valid

                //game is updated with move made

                //send LOAD_GAME to everyone

                //send Notification to all but sender that move was made

                //if game over, send Notification to all but sender

            }
            case LEAVE -> { //removes player from connection pool (and game)
                //remove sender from pool

                //send everyone left Notification that they were removed

            }
            case RESIGN -> { //sets game in completed state
                //set game as complete

                //send Notification to everyone that game is over

            }

        }
    }

    @Override
    public void handleClose(WsCloseContext ctx) {
        System.out.println("Websocket closed");
    }

}
