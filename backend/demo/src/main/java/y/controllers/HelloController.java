package y.controllers;

import io.javalin.http.Context;
import java.util.Map;

public class HelloController {
    public static void hello(Context ctx) {
        ctx.json(Map.of("message", "Bonjour depuis le backend Java"));
    }
}
