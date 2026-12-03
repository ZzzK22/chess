package websocket;

import chess.ChessMove;
import com.google.gson.Gson;
import io.javalin.websocket.*;
import org.eclipse.jetty.websocket.api.Session;
import org.jetbrains.annotations.NotNull;
import shared.ErrorResponses;
import websocket.commands.UserGameCommand;
import websocket.messages.ServerMessage;
import websocket.messages.ServerMessage.ServerMessageType;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;


public class WebSocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler {
    HashMap<Integer, ArrayList<Session>> connections;

    public WebSocketHandler(){
        connections = new HashMap<>();
    }

    public void handleConnect(@NotNull WsConnectContext ctx) throws Exception {
        System.out.println("Websocket connected!");
        ctx.enableAutomaticPings();
    }

    public void handleMessage(@NotNull WsMessageContext ctx) throws Exception {
        Gson gson = new Gson();
        UserGameCommand message = gson.fromJson(ctx.message(), UserGameCommand.class);
        switch (message.getCommandType()){
            case null -> ctx.session.getRemote().sendString(new Gson().toJson(new ServerMessage(ServerMessageType.ERROR, "Unrecognized command type")));
            case CONNECT -> connect(message, ctx);
            case MAKE_MOVE -> makeMove(message, ctx);
            case LEAVE -> leave(message, ctx);
            case RESIGN -> resign(message, ctx);
        }
    }

    private void connect(UserGameCommand message, WsMessageContext ctx) {
        // TODO: verify inputs
        var inGameConnections = connections.get(message.getGameID());
        broadcast(message.getGameID(), new ServerMessage(ServerMessage.ServerMessageType.NOTIFICATION, "Someone joined the game"));
        if(inGameConnections == null){
            ArrayList<Session> list = new ArrayList<>();
            list.add(ctx.session);
            connections.put(message.getGameID(), list);
        } else {
            inGameConnections.add(ctx.session);
        }
    }

    private ErrorResponses leave(UserGameCommand message, WsMessageContext ctx) {
        // TODO: verify inputs
        if(connections.get(message.getGameID()) != null){

            ArrayList<Session> list = new ArrayList<>();
            connections.get(message.getGameID()).remove(ctx.session);
            return broadcast(message.getGameID(), new ServerMessage(ServerMessage.ServerMessageType.NOTIFICATION, "Someone left the game"));
        }
        return ErrorResponses.GameExistsnt;
    }

    private ErrorResponses makeMove(UserGameCommand message, WsMessageContext ctx){
        ChessMove move = message.move;
        int fromCol = move.getStartPosition().getColumn();
        int toCol = move.getStartPosition().getColumn();
        int fromRow = move.getStartPosition().getColumn();
        int toRow = move.getStartPosition().getColumn();
        if (fromCol > 8 || fromCol < 1 ||
            toCol   > 8 || toCol   < 1 ||
            fromRow > 8 || fromRow < 1 ||
            toRow   > 8 || toRow   < 1){
            return ErrorResponses.InvalidMove;
        }
        if(message.getGameID() == null){
            return ErrorResponses.GameExistsnt;
        }
        ErrorResponses error = WebSocketService.makeMove(move, message.getGameID(), message.getAuthToken());
        if(error == null) {
            broadcast(message.getGameID(), new ServerMessage(ServerMessageType.NOTIFICATION, new Gson().toJson(move)), ctx.session);
            return null;
        }
        return ErrorResponses.DataAccessError;

    }

    private ErrorResponses resign(UserGameCommand message, WsMessageContext ctx){
        // TODO: implement
        return ErrorResponses.DataAccessError;
    }

    private ErrorResponses broadcast(int gameID, ServerMessage message) {
        return broadcast(gameID, message, null);
    }
    private ErrorResponses broadcast(int gameID, ServerMessage message, Session exclude) {
        for (var connection : connections.get(gameID)) {
            try {
                if (!connection.equals(exclude)) {
                    connection.getRemote().sendString(new Gson().toJson(message));
                }
            } catch (IOException e) {
                return ErrorResponses.MajorError;
            }
        }
        return null;
    }

    public void handleClose(@NotNull WsCloseContext ctx) throws Exception {
        System.out.println("Websocket closed");

    }
}
