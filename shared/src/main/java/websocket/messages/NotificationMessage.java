package websocket.messages;

public class NotificationMessage extends ServerMessage {
    public String message;
    public NotificationMessage(String givenMessage) {
        super(ServerMessageType.NOTIFICATION);
        message = givenMessage;
    }
}
