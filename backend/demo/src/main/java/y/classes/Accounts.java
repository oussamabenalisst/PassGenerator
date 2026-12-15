package y.classes;

import java.util.Date;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import y.utils.DatabaseConnection;
import y.classes.Users;

public class Accounts extends Users {
    int id_account;
    String account_type;
    String account_pass;
    Date date_created;
    Date date_updated;
    String details_encryption;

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

}
