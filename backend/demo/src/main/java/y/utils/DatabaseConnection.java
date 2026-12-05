package y.utils;

import io.github.cdimascio.dotenv.Dotenv;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {

    private static final Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
    private static final String URL = "jdbc:oracle:thin:@" + dotenv.get("DB_HOST", "localhost") + ":" + dotenv.get("DB_PORT", "1521") + "/" + dotenv.get("DB_SERVICE_NAME", "FREEPDB1");
    private static final String USER = dotenv.get("DB_USERNAME", "");
    private static final String PASS = dotenv.get("DB_PASSWORD", "");

    private DatabaseConnection() {
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASS);
    }

    public static boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (SQLException e) {
            System.err.println("Database connection error: " + e.getMessage());
            return false;
        }
    }
}
