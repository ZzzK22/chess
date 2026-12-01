package websocket;

import chess.ChessGame;
import dataaccess.DataAccess;
import dataaccess.sql.MariadbDataAccess;
import shared.ErrorResponses;
import shared.GameData;
import shared.ResponseData;

public class WebSocketDAO {
    static DataAccess mariadbDataAccess = new MariadbDataAccess();
    public static ResponseData<GameData> getGame(int gameID) {
        return mariadbDataAccess.getGameData(gameID);
    }

    public static ErrorResponses updateGame(int gameID, ChessGame game) {
        // TODO: implement
        return ErrorResponses.DataAccessError;
    }
}
