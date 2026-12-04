package websocket;

import chess.ChessGame;
import com.google.gson.Gson;
import dataaccess.DataAccess;
import dataaccess.sql.DatabaseManager;
import dataaccess.sql.MariadbDataAccess;
import shared.AuthData;
import shared.ErrorResponses;
import shared.GameData;
import shared.ResponseData;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public class WebSocketDAO {
    static DataAccess mariadbDataAccess = new MariadbDataAccess();
    public static ResponseData<GameData> getGame(int gameID) {
        return mariadbDataAccess.getGameData(gameID);
    }

    public static ResponseData<GameData> updateGame(int gameID, ChessGame game) {
        try(Connection conn = DatabaseManager.getConnection()){
            String statement = "UPDATE games SET game_data = ? WHERE id = ?;";
            try(PreparedStatement ps = conn.prepareStatement(statement)){
                ps.setString(1, new Gson().toJson(game));
                ps.setInt(2, gameID);
                ps.executeUpdate();
            }

        } catch (SQLException e){
            return new ResponseData<>(ErrorResponses.DataAccessError, null);
        }
        return getGame(gameID);
    }

    public static ErrorResponses endGame(int gameID, Boolean winnerWhite) {
        try(Connection conn = DatabaseManager.getConnection()){
            String statement = "UPDATE games SET winner_white = ? WHERE id = ?;";
            try(PreparedStatement ps = conn.prepareStatement(statement)){
                ps.setBoolean(1, winnerWhite);
                ps.setInt(2, gameID);
                ps.executeUpdate();
            }

        } catch (SQLException e){
            return ErrorResponses.DataAccessError;
        }
        return null;
    }

    public static ResponseData<AuthData> getAuthData(String authToken) {
        return mariadbDataAccess.getAuthData(authToken);
    }

    public static void leaveGame(Integer gameID, boolean isWhite) {
        mariadbDataAccess.joinGame(null, isWhite, gameID);
    }
}
