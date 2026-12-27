package y.classes;

import y.utils.AesGcmService;
import java.util.Date;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import y.utils.DatabaseConnection;
import java.util.List;
import java.util.ArrayList;

public class Accounts extends Users {
    private int id_account;
    private String account_type;
    private String account_username;
    private String account_pass;
    private Date date_created;
    private Date date_updated;

    public Accounts(Users user, int id_account, String account_type, String account_username, String account_pass,
            Date date_created,
            Date date_updated) {
        super(user.getId_user(), user.getEmail(), user.getUsername(), user.getPhone(), user.getPassword(),
                user.getId_role());
        this.id_account = id_account;
        this.account_type = account_type;
        this.account_username = account_username;
        this.account_pass = account_pass;
        this.date_created = date_created;
        this.date_updated = date_updated;
    }

    public Accounts(Users user) {
        super(user.getId_user(), user.getEmail(), user.getUsername(), user.getPhone(), user.getPassword(),
                user.getId_role());
        this.id_account = 0;
        this.account_type = null;
        this.account_username = null;
        this.account_pass = null;
        this.date_created = null;
        this.date_updated = null;
    }

    public Accounts(int id_account, String account_type, String account_username, String account_pass,
            Date date_created,
            Date date_updated) {
        super(0, null, null, null, null, 0);
        this.id_account = id_account;
        this.account_type = account_type;
        this.account_username = account_username;
        this.account_pass = account_pass;
        this.date_created = date_created;
        this.date_updated = date_updated;
    }

    public Accounts(Users user, Accounts account) {
        super(user.getId_user(), user.getEmail(), user.getUsername(), user.getPhone(), user.getPassword(),
                user.getId_role());
        this.id_account = account.getId_account();
        this.account_type = account.getAccount_type();
        this.account_username = account.getAccount_username();
        this.account_pass = account.getAccount_pass();
        this.date_created = account.getDate_created();
        this.date_updated = account.getDate_updated();
    }

    // Getters and Setters

    public int getId_account() {
        return id_account;
    }

    public void setId_account(int id_account) {
        this.id_account = id_account;
    }

    public String getAccount_type() {
        return account_type;
    }

    public void setAccount_type(String account_type) {
        this.account_type = account_type;
    }

    public String getAccount_username() {
        return account_username;
    }

    public void setAccount_username(String account_username) {
        this.account_username = account_username;
    }

    public String getAccount_pass() {
        return account_pass;
    }

    public void setAccount_pass(String account_pass) {
        this.account_pass = account_pass;
    }

    public Date getDate_created() {
        return date_created;
    }

    public void setDate_created(Date date_created) {
        this.date_created = date_created;
    }

    public Date getDate_updated() {
        return date_updated;
    }

    public void setDate_updated(Date date_updated) {
        this.date_updated = date_updated;
    }

    public boolean exists() {
        String sql = "SELECT * FROM accounts WHERE id_account = ?";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, this.id_account);
            ResultSet rs = stmt.executeQuery();
            return rs.next();
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<Accounts> getAllAccounts() {
        String sql = "SELECT * FROM accounts";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ResultSet rs = ps.executeQuery();
            List<Accounts> accounts = new ArrayList<>();
            while (rs.next()) {
                accounts.add(new Accounts(
                        rs.getInt("id_account"),
                        rs.getString("account_type"),
                        rs.getString("account_username"),
                        rs.getString("account_pass"),
                        rs.getTimestamp("date_created"),
                        rs.getTimestamp("date_updated")));
            }
            return accounts;
        } catch (SQLException e) {
            e.printStackTrace();
            return new ArrayList<>();
        }
    }

    public List<Accounts> getAllAccountsUser() {
        String sql = "select id_account, iduser, account_type, account_username, account_pass, date_created, date_updated from accounts  where iduser = ?";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, this.id_user);
            ResultSet rs = ps.executeQuery();
            List<Accounts> accounts = new ArrayList<>();
            while (rs.next()) {
                accounts.add(new Accounts(
                        rs.getInt("id_account"),
                        rs.getString("account_type"),
                        rs.getString("account_username"),
                        rs.getString("account_pass"),
                        rs.getTimestamp("date_created"),
                        rs.getTimestamp("date_updated")));
            }
            return accounts;
        } catch (SQLException e) {
            e.printStackTrace();
            return new ArrayList<>();
        }
    }

    public Accounts getAccountById() {
        AesGcmService aesService = AesGcmService.fromEnvironment();
        String sql = "SELECT * FROM accounts WHERE id_account = ? AND iduser = ?";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, this.id_account);
            ps.setInt(2, this.id_user);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new Accounts(
                        this,
                        rs.getInt("id_account"),
                        rs.getString("account_type"),
                        rs.getString("account_username"),
                        aesService.decrypt(rs.getString("account_pass")),
                        rs.getTimestamp("date_created"),
                        rs.getTimestamp("date_updated"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public boolean deleteAccount() {
        String sql = "DELETE FROM accounts WHERE id_account = ? AND iduser = ?";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, this.id_account);
            ps.setInt(2, this.id_user);
            int rowsAffected = ps.executeUpdate();
            return rowsAffected > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean update() {
        AesGcmService aesService = AesGcmService.fromEnvironment();
        String sql = "UPDATE accounts SET account_type = ?, account_username = ?, account_pass = ?, date_updated = ? WHERE id_account = ? AND iduser = ?";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            java.sql.Timestamp now = new java.sql.Timestamp(System.currentTimeMillis());
            ps.setString(1, this.account_type);
            ps.setString(2, this.account_username);
            ps.setString(3, aesService.encrypt(this.account_pass));
            ps.setTimestamp(4, now);
            ps.setInt(5, this.id_account);
            ps.setInt(6, this.id_user);
            int rowsAffected = ps.executeUpdate();
            if (rowsAffected > 0) {
                this.date_updated = now;
            }
            return rowsAffected > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean save() {
        AesGcmService aesService = AesGcmService.fromEnvironment();
        String sql = "INSERT INTO accounts (iduser, account_type, account_username, account_pass, date_created, date_updated) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql, new String[] { "id_account" })) {
            java.sql.Timestamp now = new java.sql.Timestamp(System.currentTimeMillis());
            java.sql.Timestamp created = this.date_created != null ? new java.sql.Timestamp(this.date_created.getTime())
                    : now;
            java.sql.Timestamp updated = this.date_updated != null ? new java.sql.Timestamp(this.date_updated.getTime())
                    : now;
            stmt.setInt(1, this.id_user);
            stmt.setString(2, this.account_type);
            stmt.setString(3, this.account_username);
            stmt.setString(4, aesService.encrypt(this.account_pass));
            stmt.setTimestamp(5, created);
            stmt.setTimestamp(6, updated);
            int rowsAffected = stmt.executeUpdate();
            if (rowsAffected > 0) {
                this.date_created = created;
                this.date_updated = updated;
                try (ResultSet keys = stmt.getGeneratedKeys()) {
                    if (keys != null && keys.next()) {
                        this.id_account = keys.getInt(1);
                    }
                }
            }
            return rowsAffected > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

}
