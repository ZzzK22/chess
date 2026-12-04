package shared;

import chess.ChessGame;

public record GameData(ChessGame game, String whiteUsername, String blackUsername, String gameName, int gameID, Boolean winnerWhite) {
    public GameData(ChessGame game, String whiteUsername, String blackUsername, String gameName, int gameID){
        this(game, whiteUsername, blackUsername, gameName, gameID, null);
    }
}
