package y.controllers;

import y.utils.JwtService;
import io.javalin.http.Context;
import java.util.Map;
import y.classes.Users;

public class HelloController {
    public static void hello(Context ctx) {
        JwtService jwt = new JwtService();
        ctx.json(Map.of("message", jwt.generateAccessToken(new Users("oussama@gmail.com", "oussama", "+21621626245", "Password123!"))));
    }
}
