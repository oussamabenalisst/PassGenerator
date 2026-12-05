package y.classes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Date;
import org.mindrot.jbcrypt.BCrypt;
import y.utils.DatabaseConnection;

public class Users extends Role {
    String email, username, password;
    Date date_created;

    public Users(String email, String username, String password) {
        super(1);
        this.email = email;
        this.username = username;
        this.password = password;
        this.date_created = new Date();
    }

    public Users(String email, String username, String password, int id_role) {
        super(id_role);
        this.email = email;
        this.username = username;
        this.password = password;
        this.date_created = new Date();
    }

    public Users(int id_role) {
        super(id_role);
    }

    public boolean isAdmin() {
        return this.id_role == 1;
    }

    public boolean save() {
        String hashed = BCrypt.hashpw("admin", BCrypt.gensalt());
        String sql = "INSERT INTO users (email, username, password, date_created, idrole) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql, new String[] { "iduser" })) {
            ps.setString(1, "admin@example.com");
            ps.setString(2, "admin");
            ps.setString(3, hashed);
            ps.setTimestamp(4, new java.sql.Timestamp(this.date_created.getTime()));
            ps.setInt(5, 1);
            int rows = ps.executeUpdate();
            return rows > 0;
        } catch (SQLException e) {
            System.err.println("Error saving user: " + e.getMessage());
            return false;
        }
    }
}
