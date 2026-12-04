package client;

import websocket.commands.UserGameCommand;

public interface EventObserver {

    public void handleEvent(UserGameCommand command);

}
