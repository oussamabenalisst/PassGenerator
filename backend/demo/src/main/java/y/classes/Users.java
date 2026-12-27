package y.classes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Date;
import java.util.regex.Pattern;
import org.mindrot.jbcrypt.BCrypt;
import java.util.List;
import java.util.ArrayList;
import y.utils.DatabaseConnection;

public class Users extends Role {
    protected int id_user = 1;
    protected String email;
    protected String phone = "";
    protected String username;
    protected String password;

    Date date_created;

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^(?=.{1,254}$)(?=.{1,64}@)[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,20}$");
    private static final Pattern PASSWORD_PATTERN = Pattern
            .compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?[0-9]{7,15}$");

    // Constructors

    // Default constructor for with default role 2 = client

    public Users(String email, String username, String phone, String password) {
        super(2);
        this.email = email;
        this.username = username;
        this.phone = phone;
        this.password = password;
        this.date_created = new Date();
    }

    // Constructor for with specified role
    public Users(String email, String username, String phone, String password, int id_role) {
        super(id_role);
        this.email = email;
        this.username = username;
        this.phone = phone;
        this.password = password;
        this.date_created = new Date();
    }

    // Constructor for with specified role and id_user
    public Users(int id_user, String email, String username, String phone, String password, int id_role) {
        super(id_role);
        this.id_user = id_user;
        this.email = email;
        this.username = username;
        this.phone = phone;
        this.password = password;
        this.date_created = new Date();
    }

    // Constructor for DB-loaded user (preserves date_created)
    public Users(int id_user, String email, String username, String phone, String password, int id_role, Date date_created) {
        super(id_role);
        this.id_user = id_user;
        this.email = email;
        this.username = username;
        this.phone = phone;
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

    public String getPhone() {
        return phone;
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
    public void setId_user(int id_user) {
        this.id_user = id_user;
    }

    public void setEmail_User(String email) {
        this.email = email;
    }

    public void setUsername_User(String username) {
        this.username = username;
    }

    public void setPassword_User(String password) {
        this.password = password;
    }

    public void setPhone_User(String phone) {
        this.phone = phone;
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

    public boolean isValidPhone() {
        return PHONE_PATTERN.matcher(this.phone).matches();
    }

    public boolean isValid() {
        return isValidEmail() && isValidUsername() && isValidPassword() && isValidPhone();
    }

    // actions to perform on the database

    public boolean save() {
        String hashed = BCrypt.hashpw(this.password, BCrypt.gensalt());
        String sql = "INSERT INTO users (email, username, phone, password, date_created, idrole) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql, new String[] { "iduser" })) {
            ps.setString(1, this.email);
            ps.setString(2, this.username);
            ps.setString(3, this.phone);
            ps.setString(4, hashed);
            ps.setTimestamp(5, new java.sql.Timestamp(this.date_created.getTime()));
            ps.setInt(6, this.id_role);
            int rows = ps.executeUpdate();
            return rows > 0;
        } catch (SQLException e) {
            System.err.println("Error saving user: " + e.getMessage());
            return false;
        }
    }

    public boolean exists() {
        String sql = "SELECT COUNT(*) FROM users WHERE email = ? or username = ? or phone = ?";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, this.email);
            ps.setString(2, this.username);
            ps.setString(3, this.phone);
            var rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            System.err.println("Error checking if user exists: " + e.getMessage());
        }
        return false;
    }

    public Users getUserByEmail() {
        String sql = "SELECT * FROM users WHERE email = ?";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, this.email);
            var rs = ps.executeQuery();
            if (rs.next()) {
                return new Users(
                        rs.getInt("iduser"),
                        rs.getString("email"),
                        rs.getString("username"),
                        rs.getString("phone"),
                        rs.getString("password"),
                        rs.getInt("idrole"),
                        rs.getTimestamp("date_created"));
            }
        } catch (SQLException e) {
            System.err.println("Error retrieving user by email: " + e.getMessage());
        }
        return null;
    }

    public boolean update() {
        String sql = "UPDATE users SET email = ?, username = ?, phone = ?, password = ?, idrole = ? WHERE iduser = ?";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, this.email);
            ps.setString(2, this.username);
            ps.setString(3, this.phone);
            ps.setString(4, this.password);
            ps.setInt(5, this.id_role);
            ps.setInt(6, this.id_user);
            int rows = ps.executeUpdate();
            return rows > 0;
        } catch (SQLException e) {
            System.err.println("Error updating user: " + e.getMessage());
            return false;
        }
    }

    public boolean delete() {
        String deleteAccountsSql = "DELETE FROM accounts WHERE iduser = ?";
        String deleteUserSql = "DELETE FROM users WHERE iduser = ?";
        try (Connection conn = DatabaseConnection.getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            try {
                conn.setAutoCommit(false);
                try (PreparedStatement psAccounts = conn.prepareStatement(deleteAccountsSql)) {
                    psAccounts.setInt(1, this.id_user);
                    psAccounts.executeUpdate();
                }
                int rows;
                try (PreparedStatement psUser = conn.prepareStatement(deleteUserSql)) {
                    psUser.setInt(1, this.id_user);
                    rows = psUser.executeUpdate();
                }
                if (rows > 0) {
                    conn.commit();
                    return true;
                }
                conn.rollback();
                return false;
            } catch (SQLException e) {
                conn.rollback();
                System.err.println("Error deleting user: " + e.getMessage());
                return false;
            } finally {
                conn.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException e) {
            System.err.println("Error deleting user: " + e.getMessage());
            return false;
        }
    }

    public List<Users> getAllUsers() {
        String sql = "SELECT * FROM users";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            var rs = ps.executeQuery();
            var users = new ArrayList<Users>();
            while (rs.next()) {
                users.add(new Users(
                        rs.getInt("iduser"),
                        rs.getString("email"),
                        rs.getString("username"),
                        rs.getString("phone"),
                        rs.getString("password"),
                        rs.getInt("idrole"),
                        rs.getTimestamp("date_created")));
            }
            return users;
        } catch (SQLException e) {
            System.err.println("Error retrieving all users: " + e.getMessage());
            return new ArrayList<Users>();
        }
    }

    public Users getUserById(int id) {
        String sql = "SELECT * FROM users WHERE iduser = ?";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            var rs = ps.executeQuery();
            if (rs.next()) {
                return new Users(
                        rs.getInt("iduser"),
                        rs.getString("email"),
                        rs.getString("username"),
                        rs.getString("phone"),
                        rs.getString("password"),
                        rs.getInt("idrole"),
                        rs.getTimestamp("date_created"));
            }
        } catch (SQLException e) {
            System.err.println("Error retrieving user by ID: " + e.getMessage());
        }
        return null;
    }

    public boolean checkPassword(String password) {
        return BCrypt.checkpw(password, this.getPassword());
    }
}
