package env.dal;

import env.shared.entities.ProductModel;
import env.shared.entities.ShiftDef;
import env.shared.entities.Supervisor;
import env.shared.entities.Warehouse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** مستودع البيانات الأساسية: المشرفون، الموديلات، المستودعات، فترات الدوام. */
public final class MasterDataRepository {
    private final DataPaths paths;

    public MasterDataRepository(DataPaths paths) {
        this.paths = paths;
    }

    public synchronized List<Supervisor> loadSupervisors() {
        List<Supervisor> out = new ArrayList<>();
        for (Object item : readArray(paths.supervisorsFile())) {
            Map<String, Object> m = Json.map(item);
            out.add(new Supervisor(
                Json.str(m, "id", ""),
                Json.str(m, "name", ""),
                Json.str(m, "role", "مشرف إنتاج"),
                Json.str(m, "phone", ""),
                Json.bool(m, "active", true)
            ));
        }
        return out;
    }

    public synchronized void saveSupervisors(List<Supervisor> items) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Supervisor s : items) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("name", s.getName());
            m.put("role", s.getRole());
            m.put("phone", s.getPhone());
            m.put("active", s.isActive());
            out.add(m);
        }
        FileIO.writeJson(paths.supervisorsFile(), out);
    }

    public synchronized List<ProductModel> loadProducts() {
        List<ProductModel> out = new ArrayList<>();
        for (Object item : readArray(paths.productsFile())) {
            Map<String, Object> m = Json.map(item);
            out.add(new ProductModel(
                Json.str(m, "id", ""),
                Json.str(m, "code", ""),
                Json.str(m, "name", ""),
                Json.str(m, "category", ""),
                Json.str(m, "unit", "قطعة"),
                Json.bool(m, "active", true)
            ));
        }
        return out;
    }

    public synchronized void saveProducts(List<ProductModel> items) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (ProductModel p : items) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("code", p.getCode());
            m.put("name", p.getName());
            m.put("category", p.getCategory());
            m.put("unit", p.getUnit());
            m.put("active", p.isActive());
            out.add(m);
        }
        FileIO.writeJson(paths.productsFile(), out);
    }

    public synchronized List<Warehouse> loadWarehouses() {
        List<Warehouse> out = new ArrayList<>();
        for (Object item : readArray(paths.warehousesFile())) {
            Map<String, Object> m = Json.map(item);
            out.add(new Warehouse(
                Json.str(m, "id", ""),
                Json.str(m, "name", ""),
                Json.str(m, "location", ""),
                Json.str(m, "keeper", ""),
                Json.bool(m, "active", true)
            ));
        }
        return out;
    }

    public synchronized void saveWarehouses(List<Warehouse> items) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Warehouse w : items) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", w.getId());
            m.put("name", w.getName());
            m.put("location", w.getLocation());
            m.put("keeper", w.getKeeper());
            m.put("active", w.isActive());
            out.add(m);
        }
        FileIO.writeJson(paths.warehousesFile(), out);
    }

    public synchronized List<ShiftDef> loadShifts() {
        List<ShiftDef> out = new ArrayList<>();
        for (Object item : readArray(paths.shiftsFile())) {
            Map<String, Object> m = Json.map(item);
            out.add(new ShiftDef(
                Json.str(m, "id", ""),
                Json.str(m, "name", ""),
                Json.str(m, "startTime", "08:00"),
                Json.str(m, "endTime", "16:00"),
                Json.str(m, "color", "#6d191b"),
                Json.bool(m, "active", true)
            ));
        }
        return out;
    }

    public synchronized void saveShifts(List<ShiftDef> items) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (ShiftDef s : items) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("name", s.getName());
            m.put("startTime", s.getStartTime());
            m.put("endTime", s.getEndTime());
            m.put("color", s.getColor());
            m.put("active", s.isActive());
            out.add(m);
        }
        FileIO.writeJson(paths.shiftsFile(), out);
    }

    private static List<Object> readArray(Path file) {
        if (!Files.exists(file)) return new ArrayList<>();
        return Json.list(FileIO.readJson(file));
    }
}
