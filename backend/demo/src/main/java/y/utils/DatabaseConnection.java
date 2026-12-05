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

    private static Connection connection;

    private DatabaseConnection() {
    }

    public static void init() {
        try {
            connection = DriverManager.getConnection(URL, USER, PASS);
            System.out.println("Database connection established and kept open.");
        } catch (SQLException e) {
            System.err.println("Database connection failed: " + e.getMessage());
            connection = null;
        }
    }

    public static Connection getConnection() {
        if (connection == null) {
            try {
                init();
            } catch (Exception e) {
                System.err.println("Failed to initialize database connection: " + e.getMessage());
            }
        }
        if (connection != null) {
            try {
                if (connection.isClosed()) {
                    init();
                }
            } catch (SQLException e) {
                init();
            }
        }
        return connection;
    }

    public static boolean testConnection() {
        try {
            getConnection();
            return connection != null && !connection.isClosed();
        } catch (Exception e) {
            System.err.println("Database connection error: " + e.getMessage());
            return false;
        }
    }

    public static void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
            }
            connection = null;
        }
    }
}
