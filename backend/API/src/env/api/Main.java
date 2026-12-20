package env.api;

import com.sun.net.httpserver.HttpServer;
import env.bal.Services;

import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.concurrent.Executors;

/** نقطة تشغيل خادم Java REST API + تقديم الواجهة الأمامية وصور الفواتير. */
public final class Main {
    public static void main(String[] args) throws Exception {
        Path root = args.length > 0 ? Path.of(args[0]) : Path.of(".");
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 8080;

        Services services = new Services(root);
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/api/", new ApiHandler(services));
        server.createContext("/images/", new StaticHandler(services.paths.imagesDir(), "/images"));
        server.createContext("/", new StaticHandler(services.paths.frontendDir(), "/"));
        server.setExecutor(Executors.newFixedThreadPool(16));
        server.start();

        System.out.println("enventoryProgram Java Backend running at: http://localhost:" + port);
        System.out.println("Root directory: " + services.paths.root());
    }
}
