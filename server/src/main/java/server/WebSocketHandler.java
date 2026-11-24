package server;

import com.google.gson.Gson;
import io.javalin.websocket.*;
import org.eclipse.jetty.websocket.api.Session;
import org.jetbrains.annotations.NotNull;
import websocket.commands.UserGameCommand;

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
        if(message.getCommandType() == UserGameCommand.CommandType.CONNECT){
            connect(message, ctx);
        }
        System.out.println(gson.toJson(message));
    }

    private void connect(UserGameCommand message, WsMessageContext ctx) {
        if(connections.get(message.getGameID()) == null){
            ArrayList<Session> list = new ArrayList<>();
            list.add(ctx.session);
            connections.put(message.getGameID(), list);
        }
    }

    public void handleClose(@NotNull WsCloseContext ctx) throws Exception {
        System.out.println("Websocket closed");

    }
}
