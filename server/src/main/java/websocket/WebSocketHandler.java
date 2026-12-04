package websocket;

import chess.ChessGame;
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
        System.out.println("message recieved");
        Gson gson = new Gson();
        UserGameCommand message = gson.fromJson(ctx.message(), UserGameCommand.class);
        switch (message.getCommandType()){
            case null -> ctx.session.getRemote().sendString(new Gson().toJson(error("Unknown command type")));
            case CONNECT -> connect(message, ctx);
            case MAKE_MOVE -> makeMove(message, ctx);
            case LEAVE -> leave(message, ctx);
            case RESIGN -> resign(message, ctx);
        }
    }

    private void connect(UserGameCommand message, WsMessageContext ctx) {
        if(message.getGameID() == null){
            sendMessage(error("error: must provode a game ID!"), ctx.session);
            return;
        }
        if(message.getAuthToken() == null){
            sendMessage(error("error: must provode authorization!"), ctx.session);
            return;
        }
        var inGameConnections = connections.get(message.getGameID());
        var colorResponse = WebSocketService.getColor(message.getAuthToken(), message.getGameID());
        if(colorResponse.error() != null){
            sendMessage(error("error: invalid authorization!"), ctx.session);
            return;
        }
        String color = colorResponse.data();

        broadcast(message.getGameID(), notification(color + " joined the game"));
        var response = WebSocketDAO.getGame(message.getGameID());
        if(response.error() != null){
            sendMessage(error("error: Please provide a valid game ID!"), ctx.session);
        } else {
            sendMessage(loadGame(new Gson().toJson(WebSocketDAO.getGame(message.getGameID()).data())), ctx.session);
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
            sendMessage(error("error: no game ID!"), ctx.session);
            return ErrorResponses.GameExistsnt;
        }
        if(connections.get(message.getGameID()) != null){
            connections.get(message.getGameID()).remove(ctx.session);
            WebSocketService.leave(message.getGameID(), message.getAuthToken());
            return broadcast(message.getGameID(), notification("A player left the game"));
        }
        return null;
    }

    private void makeMove(UserGameCommand message, WsMessageContext ctx){
        ChessMove move = message.move;
        if(move == null){
            sendMessage(error("error: Please provide a move!"), ctx.session);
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
            sendMessage(error("error: Please provide a valid move!"), ctx.session);
            return;
        }
        if(message.getGameID() == null){
            sendMessage(error("error: Please provide a a gameID!"), ctx.session);
            return;
        }

        ResponseData<GameData> response = WebSocketService.makeMove(move, message.getGameID(), message.getAuthToken());
        if (response.error() != null) {
            sendMessage(error("error: Illegal move!"), ctx.session);
            return;
        }
        broadcast(message.getGameID(), notification(new Gson().toJson(move)), ctx.session);
        broadcast(message.getGameID(), loadGame(new Gson().toJson(response.data())));
        GameData game = response.data();
        if (game.game().isInCheckmate(ChessGame.TeamColor.WHITE) ||
            game.game().isInCheckmate(ChessGame.TeamColor.BLACK)){
            broadcast(message.getGameID(), notification("Checkmate!"));
        }
        if (game.game().isInStalemate(ChessGame.TeamColor.WHITE) ||
            game.game().isInStalemate(ChessGame.TeamColor.BLACK)){
            broadcast(message.getGameID(), notification("Stalemate!"));
        }
    }

    private void resign(UserGameCommand message, WsMessageContext ctx){
        if(message.getGameID() == null){
            sendMessage(error("error: must provide a game ID!"), ctx.session);
            return;
        }
        if(message.getAuthToken() == null){
            sendMessage(error("error: must provide authorization!"), ctx.session);
            return;
        }
        var colorResponse = WebSocketService.getColor(message.getAuthToken(), message.getGameID());
        if(colorResponse.error() != null){
            sendMessage(error("error: invalid authorization!"), ctx.session);
            return;
        }
        String color = colorResponse.data();
        if(color.equals("An observer")){
            sendMessage(error("error: observers can't resign!"), ctx.session);
            return;
        }

        ErrorResponses error = WebSocketService.resign(message.getGameID(), color.equals("White"));
        if(error != null){
            sendMessage(error("error: You can't resign!"), ctx.session);
        } else {
            broadcast(message.getGameID(), notification( color + " resigned!"));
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

    private ServerMessage notification(String data){
        return new ServerMessage(ServerMessageType.NOTIFICATION, data);
    }
    private ServerMessage error(String data){
        return new ServerMessage(ServerMessageType.ERROR, data);
    }
    private ServerMessage loadGame(String data){
        return new ServerMessage(ServerMessageType.LOAD_GAME, data);
    }

    @Override
    public void handleClose(@NotNull WsCloseContext ctx) throws Exception {
        System.out.println("Websocket closed");

    }
}
