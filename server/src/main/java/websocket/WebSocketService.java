package websocket;

import chess.ChessGame;
import chess.ChessMove;
import chess.InvalidMoveException;
import shared.ErrorResponses;

public class WebSocketService {
    public static ErrorResponses makeMove(ChessMove move, int gameID, String authToken) {
        var gameResponse = WebSocketDAO.getGame(gameID);
        var authResponse = WebSocketDAO.getAuthData(authToken);
        if(gameResponse.error() != null){
            return gameResponse.error();
        }
        ChessGame game = gameResponse.data().game();

        try {
            game.makeMove(move);
        } catch (InvalidMoveException e) {
            return ErrorResponses.IllegalMove;
        }
        return WebSocketDAO.updateGame(gameID, game);

    }
}
