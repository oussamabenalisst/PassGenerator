package y.classes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Date;
import java.util.regex.Pattern;
import org.mindrot.jbcrypt.BCrypt;
import y.utils.DatabaseConnection;

public class Users extends Role {
    int id_user = 1;
    String email, username, password;
    Date date_created;
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^(?=.{1,254}$)(?=.{1,64}@)[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,20}$");
    private static final Pattern PASSWORD_PATTERN = Pattern
            .compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,}$");

    // Constructors

    public Users(String email, String username, String password) {
        super(2);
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

    public Users(int id_user, String email, String username, String password, Date date_created, int id_role) {
        super(id_role);
        this.id_user = id_user;
        this.email = email;
        this.username = username;
        this.password = password;
        this.date_created = date_created;
    }

    // Getters

    public int getId_user() {
        return id_user;
    }

    public String getEmail() {
        return email;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public Date getDate_created() {
        return date_created;
    }

    public int getId_role() {
        return id_role;
    }

    // Setters
    public void setEmail_User(String email) {
        this.email = email;
    }

    public void setUsername_User(String username) {
        this.username = username;
    }

    public void setPassword_User(String password) {
        this.password = password;
    }

    // Validation methods

    public boolean isAdmin() {
        return this.id_role == 1;
    }

    public boolean isValidEmail() {
        return EMAIL_PATTERN.matcher(this.email).matches();
    }

    public boolean isValidUsername() {
        return USERNAME_PATTERN.matcher(this.username).matches();
    }

    public boolean isValidPassword() {
        return PASSWORD_PATTERN.matcher(this.password).matches();
    }

    public boolean isValid() {
        return isValidEmail() && isValidUsername() && isValidPassword();
    }

    // actions to perform on the database

    public boolean save() {
        String hashed = BCrypt.hashpw(this.password, BCrypt.gensalt());
        String sql = "INSERT INTO users (email, username, password, date_created, idrole) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql, new String[] { "iduser" })) {
            ps.setString(1, this.email);
            ps.setString(2, this.username);
            ps.setString(3, hashed);
            ps.setTimestamp(4, new java.sql.Timestamp(this.date_created.getTime()));
            ps.setInt(5, this.id_role);
            int rows = ps.executeUpdate();
            return rows > 0;
        } catch (SQLException e) {
            System.err.println("Error saving user: " + e.getMessage());
            return false;
        }
    }
}
