package websocket;

import chess.ChessGame;
import chess.ChessMove;
import chess.InvalidMoveException;
import shared.ErrorResponses;

public class WebSocketService {
    public static ErrorResponses makeMove(ChessMove move, int gameID) {
        var response = WebSocketDAO.getGame(gameID);
        if(response.error() != null){
            return response.error();
        }
        ChessGame game = response.data().game();

        try {
            game.makeMove(move);
        } catch (InvalidMoveException e) {
            return ErrorResponses.IllegalMove;
        }
        return WebSocketDAO.updateGame(gameID, game);

    }
}
