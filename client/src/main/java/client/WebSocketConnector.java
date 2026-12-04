package client;


import com.google.gson.Gson;
import jakarta.websocket.*;
import shared.ErrorResponses;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Scanner;

public class WebSocketConnector extends Endpoint {
    private String url;
    public Session session;

    WebSocketConnector(String url) {
        this.url = url.replace("http", "ws");
        this.url = this.url + "/ws";
    }

    public static void main(String[] args){
        var ws = new WebSocketConnector("http://localhost:8080");
        ws.connect();
        Scanner scanner = new Scanner(System.in);
        for(;;){ ws.send(scanner.nextLine());}
    }

    public ErrorResponses connect(){
        URI uri;

        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            return ErrorResponses.InvalidURL;
        }
        WebSocketContainer container = ContainerProvider.getWebSocketContainer();
        try{
            this.session = container.connectToServer(this, uri);
        } catch (Exception ex){
            return ErrorResponses.MajorError;
        }
        session.addMessageHandler(new MessageHandler.Whole<String>() {
            public void onMessage(String msg) {
                msg = msg.replaceFirst("game", "data")
                         .replaceFirst("errorMessage", "data")
                         .replaceFirst("message", "data");
                ServerMessage message = new Gson().fromJson(msg, ServerMessage.class);
                switch (message.getServerMessageType()){
                    case ERROR -> REPL.error(message);
                    case NOTIFICATION -> REPL.notification(message);
                    case LOAD_GAME -> REPL.loadGame(message);
                }
            }
        });
        return null;
    }

    public ErrorResponses send(String msg){
        try {
            this.session.getBasicRemote().sendText(msg);
        } catch (IOException e) {
            System.out.println("You probably need to setup your WebSocketConnector before sending something");
            return ErrorResponses.MajorError;
        } catch (Exception e){
            System.out.println(e.toString());
            return ErrorResponses.MajorError;
        }
        return null;
    }

    public void onOpen(Session session, EndpointConfig endpointConfig) {

    }
}
