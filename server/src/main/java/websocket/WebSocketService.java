package websocket;

import chess.ChessGame;
import chess.ChessMove;
import chess.InvalidMoveException;
import shared.ErrorResponses;
import shared.GameData;
import shared.ResponseData;

public class WebSocketService {
    public static ResponseData<GameData> makeMove(ChessMove move, int gameID, String authToken) {
        var gameResponse = WebSocketDAO.getGame(gameID);
        if(gameResponse.error() != null){
            return new ResponseData<>(gameResponse.error(), null);
        }
        var authResponse = WebSocketDAO.getAuthData(authToken);
        if(authResponse.error() != null){
            return new ResponseData<>(authResponse.error(), null);
        }
        if(authResponse.data() == null){
            return new ResponseData<>(ErrorResponses.InvalidAuthToken, null);
        }
        ChessGame game = gameResponse.data().game();
        boolean isWhite;
        if(authResponse.data().username().equals(gameResponse.data().whiteUsername())){
            isWhite = true;
        } else if(authResponse.data().username().equals(gameResponse.data().blackUsername())){
            isWhite = false;
        } else {
            return new ResponseData<>(ErrorResponses.InvalidUsername, null);
        }
        if(game.getBoard().getPiece(move.getStartPosition()).getTeamColor() == ChessGame.TeamColor.WHITE != isWhite){
            return new ResponseData<>(ErrorResponses.IllegalMove, null);
        }

        if(gameResponse.data().winnerWhite() != null){
            return new ResponseData<>(ErrorResponses.GameExistsnt, null);
        }

        try {
            game.makeMove(move);
        } catch (InvalidMoveException e) {
            return new ResponseData<>(ErrorResponses.IllegalMove, null);
        }
        return WebSocketDAO.updateGame(gameID, game);
    }

    public static ResponseData<String> getColor(String authToken, int gameID) {
        var authResponse = WebSocketDAO.getAuthData(authToken);
        if(authResponse.error() != null){
            return new ResponseData<>(authResponse.error(), null);
        }
        if(authResponse.data() == null){
            return new ResponseData<>(ErrorResponses.InvalidAuthToken, null);
        }

        var gameResponse = WebSocketDAO.getGame(gameID);
        if(gameResponse.error() != null){
            return new ResponseData<>(gameResponse.error(), null);
        }
        if(gameResponse.data() == null){
            return new ResponseData<>(ErrorResponses.GameExistsnt, null);
        }

        if(authResponse.data().username().equals(gameResponse.data().whiteUsername())){
            return new ResponseData<>(null, "White");
        } else if(authResponse.data().username().equals(gameResponse.data().blackUsername())){
            return new ResponseData<>(null, "Black");
        } else {
            return new ResponseData<>(null, "An observer");
        }
    }

    public static ErrorResponses resign(Integer gameID, boolean white) {
        var response = WebSocketDAO.getGame(gameID);
        if(response.error() != null){
            return response.error();
        }
        var game = response.data();
        if(game.winnerWhite() != null){
            return ErrorResponses.GameExistsnt;
        }
        return WebSocketDAO.endGame(gameID, white);
    }

    public static void leave(Integer gameID, String authToken) {
        var response = getColor(authToken, gameID);
        if(response.error() != null){
            return;
        }
        if(response.data().equals("An observer")){
            return;
        }
        WebSocketDAO.leaveGame(gameID, response.data().equals("White"));
    }
}
