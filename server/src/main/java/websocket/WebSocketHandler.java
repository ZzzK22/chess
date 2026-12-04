package websocket;

import chess.ChessMove;
import com.google.gson.Gson;
import io.javalin.websocket.*;
import org.eclipse.jetty.websocket.api.Session;
import org.jetbrains.annotations.NotNull;
import shared.ErrorResponses;
import shared.GameData;
import shared.ResponseData;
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

    @Override
    public void handleConnect(@NotNull WsConnectContext ctx) throws Exception {
        System.out.println("Websocket connected!");
        ctx.enableAutomaticPings();
    }

    @Override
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
        if(message.getGameID() == null){
            sendMessage(new ServerMessage(ServerMessageType.ERROR, "error: must provode a game ID!"), ctx.session);
            return;
        }
        if(message.getAuthToken() == null){
            sendMessage(new ServerMessage(ServerMessageType.ERROR, "error: must provode authorization!"), ctx.session);
            return;
        }
        var inGameConnections = connections.get(message.getGameID());
        var colorResponse = WebSocketService.getColor(message.getAuthToken(), message.getGameID());
        if(colorResponse.error() != null){
            sendMessage(new ServerMessage(ServerMessageType.ERROR, "error: invalid authorization!"), ctx.session);
            return;
        }
        String color = colorResponse.data();

        broadcast(message.getGameID(), new ServerMessage(ServerMessage.ServerMessageType.NOTIFICATION, color + " joined the game"));
        var response = WebSocketDAO.getGame(message.getGameID());
        if(response.error() != null){
            sendMessage(new ServerMessage(ServerMessageType.ERROR, "error: Please provide a valid game ID!"), ctx.session);
        } else {
            sendMessage(new ServerMessage(ServerMessageType.LOAD_GAME, new Gson().toJson(WebSocketDAO.getGame(message.getGameID()).data())), ctx.session);
        }
        if(inGameConnections == null){
            ArrayList<Session> list = new ArrayList<>();
            list.add(ctx.session);
            connections.put(message.getGameID(), list);
        } else {
            inGameConnections.add(ctx.session);
        }
    }

    private ErrorResponses leave(UserGameCommand message, WsMessageContext ctx) {
        if(message.getGameID() == null){
            sendMessage(new ServerMessage(ServerMessageType.ERROR, "error: no game ID!"), ctx.session);
            return ErrorResponses.GameExistsnt;
        }
        if(connections.get(message.getGameID()) != null){
            connections.get(message.getGameID()).remove(ctx.session);
            WebSocketService.leave(message.getGameID(), message.getAuthToken());
            return broadcast(message.getGameID(), new ServerMessage(ServerMessage.ServerMessageType.NOTIFICATION, "A player left the game"));
        }
        return null;
    }

    private void makeMove(UserGameCommand message, WsMessageContext ctx){
        ChessMove move = message.move;
        if(move == null){
            sendMessage(new ServerMessage(ServerMessageType.ERROR, "error: Please provide a move!"), ctx.session);
            return;
        }
        int fromCol = move.getStartPosition().getColumn();
        int toCol = move.getEndPosition().getColumn();
        int fromRow = move.getStartPosition().getRow();
        int toRow = move.getEndPosition().getRow();
        if (fromCol > 8 || fromCol < 1 ||
            toCol   > 8 || toCol   < 1 ||
            fromRow > 8 || fromRow < 1 ||
            toRow   > 8 || toRow   < 1){
            sendMessage(new ServerMessage(ServerMessageType.ERROR, "error: Please provide a valid move!"), ctx.session);
            return;
        }
        if(message.getGameID() == null){
            sendMessage(new ServerMessage(ServerMessageType.ERROR, "error: Please provide a a gameID!"), ctx.session);
            return;
        }

        ResponseData<GameData> response = WebSocketService.makeMove(move, message.getGameID(), message.getAuthToken());
        if (response.error() != null) {
            sendMessage(new ServerMessage(ServerMessageType.ERROR, "error: Illegal move!"), ctx.session);
            return;
        }
        broadcast(message.getGameID(), new ServerMessage(ServerMessageType.NOTIFICATION, new Gson().toJson(move)), ctx.session);
        broadcast(message.getGameID(), new ServerMessage(ServerMessageType.LOAD_GAME, new Gson().toJson(response.data())));
        //if(WebSocketService.)
    }

    private void resign(UserGameCommand message, WsMessageContext ctx){
        if(message.getGameID() == null){
            sendMessage(new ServerMessage(ServerMessageType.ERROR, "error: must provide a game ID!"), ctx.session);
            return;
        }
        if(message.getAuthToken() == null){
            sendMessage(new ServerMessage(ServerMessageType.ERROR, "error: must provide authorization!"), ctx.session);
            return;
        }
        var colorResponse = WebSocketService.getColor(message.getAuthToken(), message.getGameID());
        if(colorResponse.error() != null){
            sendMessage(new ServerMessage(ServerMessageType.ERROR, "error: invalid authorization!"), ctx.session);
            return;
        }
        String color = colorResponse.data();
        if(color.equals("An observer")){
            sendMessage(new ServerMessage(ServerMessageType.ERROR, "error: observers can't resign!"), ctx.session);
            return;
        }

        ErrorResponses error = WebSocketService.resign(message.getGameID(), color.equals("White"));
        if(error != null){
            sendMessage(new ServerMessage(ServerMessageType.ERROR, "error: You can't resign!"), ctx.session);
        } else {
            broadcast(message.getGameID(), new ServerMessage(ServerMessageType.NOTIFICATION, color + " resigned!"));
        }
    }

    private ErrorResponses broadcast(int gameID, ServerMessage message) {
        return broadcast(gameID, message, null);
    }
    private ErrorResponses broadcast(int gameID, ServerMessage message, Session exclude) {
        var connectionsList = connections.get(gameID);
        if (connectionsList != null) {
            for (var connection : connections.get(gameID)) {
                if (!connection.equals(exclude)) {
                    sendMessage(message, connection);
                }
            }
        }
        return null;
    }

    private ErrorResponses sendMessage(ServerMessage message, Session target) {
        String fieldName;
        switch(message.getServerMessageType()){
            case ERROR -> fieldName = "errorMessage";
            case LOAD_GAME -> fieldName = "game";
            case NOTIFICATION -> fieldName = "message";
            default -> fieldName = "data";
        }
        try {
            target.getRemote().sendString(new Gson().toJson(message).replace("data", fieldName));
        } catch (IOException e) {
            return ErrorResponses.MajorError;
        }
        return null;
    }

    @Override
    public void handleClose(@NotNull WsCloseContext ctx) throws Exception {
        System.out.println("Websocket closed");

    }
}
