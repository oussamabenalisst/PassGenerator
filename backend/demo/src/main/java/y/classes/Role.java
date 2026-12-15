package y.classes;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import y.utils.DatabaseConnection;

public class Role {
    protected int id_role = 1;
    protected String role_name = "";

    public Role(int id_role, String role_name) {
        this.id_role = id_role;
        this.role_name = role_name;
    }

    public Role(int id_role) {
        this.id_role = id_role;
    }

    public int getId_role() {
        return id_role;
    }

    public void setId_role(int id_role) {
        this.id_role = id_role;
    }

    public String getRole_name() {
        return role_name;
    }

    public void setRole_name(String role_name) {
        this.role_name = role_name;
    }

    public boolean exists() {
        String sql = "SELECT * FROM roles WHERE id_role = ?";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, this.id_role);
            ResultSet rs = stmt.executeQuery();
            return rs.next();
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }

    }

    public Role[] getAllRoles() {
        String sql = "SELECT * FROM roles";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ResultSet rs = ps.executeQuery();
            Role[] roles = new Role[0];
            while (rs.next()) {
                roles = java.util.Arrays.copyOf(roles, roles.length + 1);
                roles[roles.length - 1] = new Role(
                        rs.getInt("id_role"),
                        rs.getString("role_name"));
            }
            return roles;
        } catch (SQLException e) {
            System.err.println("Error retrieving all roles: " + e.getMessage());
            return new Role[0];
        }
    }

    private Role getRoleById() {
        String sql = "SELECT * FROM roles WHERE id_role = ?";
        try (Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, this.id_role);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new Role(
                        rs.getInt("id_role"),
                        rs.getString("role_name"));
            }
        } catch (SQLException e) {
            System.err.println("Error retrieving role by ID: " + e.getMessage());
        }
        return null;
    }
}
