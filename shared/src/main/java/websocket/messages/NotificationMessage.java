package websocket.messages;

public class NotificationMessage extends ServerMessage {
    String message;
    public NotificationMessage(String givenMessage) {
        super(ServerMessageType.NOTIFICATION);
        message = givenMessage;
    }
}
