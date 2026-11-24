package server;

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

    WebSocketHandler(){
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

    private ErrorResponses connect(UserGameCommand message, WsMessageContext ctx) {
        // TODO: verify inputs
        var inGameConnections = connections.get(message.getGameID());
        if(inGameConnections == null){
            ArrayList<Session> list = new ArrayList<>();
            list.add(ctx.session);
            connections.put(message.getGameID(), list);
        } else {
            inGameConnections.add(ctx.session);
        }
        return broadcast(message.getGameID(), new ServerMessage(ServerMessage.ServerMessageType.NOTIFICATION, "Someone joined the game"));
    }

    private ErrorResponses leave(UserGameCommand message, WsMessageContext ctx) {
        // TODO: verify inputs
        if(connections.get(message.getGameID()) != null){

            ArrayList<Session> list = new ArrayList<>();
            list.add(ctx.session);
            connections.put(message.getGameID(), list);
        }
        return broadcast(message.getGameID(), new ServerMessage(ServerMessage.ServerMessageType.NOTIFICATION, "Someone joined the game"));
    }

    private ErrorResponses broadcast(int gameID, ServerMessage message) {
        for (var connection : connections.get(gameID)) {
            try {
                connection.getRemote().sendString(new Gson().toJson(message));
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
