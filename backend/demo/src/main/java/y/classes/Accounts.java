package y.classes;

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
    private String account_pass;
    private Date date_created;
    private Date date_updated;
    private String details_encryption;

    Accounts(int id_account, String account_type, String account_pass, Date date_created, Date date_updated,
            String details_encryption, int id_user, String email, String username, String phone, String password,
            int id_role) {
        super(id_user, email, username, phone, password, id_role);
        this.id_account = id_account;
        this.account_type = account_type;
        this.account_pass = account_pass;
        this.date_created = date_created;
        this.date_updated = date_updated;
        this.details_encryption = details_encryption;
    }

    Accounts(Users user, int id_account, String account_type, String account_pass, Date date_created, Date date_updated,
            String details_encryption) {
        super(user.getId_user(), user.getEmail(), user.getUsername(), user.getPhone(), user.getPassword(),
                user.getId_role());
        this.id_account = id_account;
        this.account_type = account_type;
        this.account_pass = account_pass;
        this.date_created = date_created;
        this.date_updated = date_updated;
        this.details_encryption = details_encryption;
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

    public String getDetails_encryption() {
        return details_encryption;
    }

    public void setDetails_encryption(String details_encryption) {
        this.details_encryption = details_encryption;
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

    public List<Accounts> getAllAccountsUser() {
        String sql = "SELECT * FROM accounts where iduser = ?";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, this.id_user);
            ResultSet rs = ps.executeQuery();
            List<Accounts> accounts = new ArrayList<>();
            while (rs.next()) {
                accounts.add(new Accounts(
                        rs.getInt("id_account"),
                        rs.getString("account_type"),
                        rs.getString("account_pass"),
                        rs.getDate("date_created"),
                        rs.getDate("date_updated"),
                        rs.getString("details_encryption"),
                        rs.getInt("iduser"),
                        null, null, null, null, 0));
            }
            return accounts;
        } catch (SQLException e) {
            e.printStackTrace();
            return new ArrayList<>();
        }
    }

    public boolean save() {
        String sql = "INSERT INTO accounts (iduser, account_type, account_pass, date_created, date_updated, details_encryption) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, this.id_user);
            stmt.setString(2, this.account_type);
            stmt.setString(3, this.account_pass);
            stmt.setDate(4, new java.sql.Date(this.date_created.getTime()));
            stmt.setDate(5, new java.sql.Date(this.date_updated.getTime()));
            stmt.setString(6, this.details_encryption);
            int rowsAffected = stmt.executeUpdate();
            return rowsAffected > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

}
