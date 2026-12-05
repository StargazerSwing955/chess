package client;

import websocket.messages.ServerMessage;

public interface EventObserver {

    public void handleEvent(ServerMessage message, String msg);

}
