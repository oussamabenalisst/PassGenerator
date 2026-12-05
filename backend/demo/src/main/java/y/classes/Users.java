package y.classes;

import java.util.Date;

public class Users {
    int id, id_role;
    String email, username, password;
    Date date_created;

    public Users(int id, int id_role, String email, String username, String password, Date date_created) {
        this.id = id;
        this.id_role = id_role;
        this.email = email;
        this.username = username;
        this.password = password;
        this.date_created = date_created;
    }
}
