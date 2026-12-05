package y.classes;

import java.util.Date;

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
}
