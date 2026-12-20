package env.dal;

import java.nio.file.Path;

/** مسارات المشروع الموحدة (نفس بنية مجلدات Products). */
public final class DataPaths {
    private final Path root;

    public DataPaths(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    public Path root() { return root; }
    public Path configFile() { return root.resolve("config.json"); }
    public Path dataDir() { return root.resolve("data base"); }
    public Path frontendDir() { return root.resolve("frontend"); }
    public Path imagesDir() { return root.resolve("images"); }
    public Path invoicesDir() { return imagesDir().resolve("invoices"); }

    public Path supervisorsFile() { return dataDir().resolve("supervisors.json"); }
    public Path productsFile() { return dataDir().resolve("products.json"); }
    public Path warehousesFile() { return dataDir().resolve("warehouses.json"); }
    public Path shiftsFile() { return dataDir().resolve("shifts.json"); }
    public Path auditsFile() { return dataDir().resolve("audits.json"); }
}
