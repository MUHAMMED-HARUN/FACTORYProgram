package env.bal;

import env.dal.AuditRepository;
import env.dal.InvoiceStorageRepository;
import env.dal.Json;
import env.shared.entities.AppConfig;
import env.shared.entities.AuditSummary;
import env.shared.entities.CustomFieldDef;
import env.shared.entities.DispatchInvoice;
import env.shared.entities.ProductModel;
import env.shared.entities.ProductionAudit;
import env.shared.entities.ShiftDef;
import env.shared.entities.Supervisor;
import env.shared.entities.Warehouse;
import env.shared.entities.ZipImportResult;
import env.shared.exceptions.BusinessException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** منطق تدقيق الإنتاج والإخراج إلى المستودعات، التحقق، التلخيص، وتصدير CSV. */
public final class AuditService {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private final AuditRepository audits;
    private final MasterDataService master;
    private final ConfigService config;
    private final InvoiceStorageRepository invoices;

    public AuditService(AuditRepository audits, MasterDataService master, ConfigService config, InvoiceStorageRepository invoices) {
        this.audits = audits;
        this.master = master;
        this.config = config;
        this.invoices = invoices;
    }

    public List<ProductionAudit> list(Map<String, String> filters) {
        List<ProductionAudit> all = audits.loadAll();
        String dateFrom = f(filters, "dateFrom");
        String dateTo = f(filters, "dateTo");
        String supervisorId = f(filters, "supervisorId");
        String productId = f(filters, "productId");
        String warehouseId = f(filters, "warehouseId");
        String shiftId = f(filters, "shiftId");
        String hasDispatch = f(filters, "hasDispatch");
        String q = f(filters, "q").toLowerCase(Locale.ROOT);

        List<ProductionAudit> filtered = new ArrayList<>();
        for (ProductionAudit a : all) {
            if (!dateFrom.isEmpty() && a.getAuditDate().compareTo(dateFrom) < 0) continue;
            if (!dateTo.isEmpty() && a.getAuditDate().compareTo(dateTo) > 0) continue;
            if (!supervisorId.isEmpty() && !a.getSupervisorId().equals(supervisorId)) continue;
            if (!productId.isEmpty() && !a.getProductId().equals(productId)) continue;
            if (!warehouseId.isEmpty() && !a.getWarehouseId().equals(warehouseId)) continue;
            if (!shiftId.isEmpty() && !a.getShiftId().equals(shiftId)) continue;
            if (!hasDispatch.isEmpty()) {
                boolean want = "true".equalsIgnoreCase(hasDispatch) || "1".equals(hasDispatch);
                if (a.isHasDispatch() != want) continue;
            }
            if (!q.isEmpty()) {
                String hay = (a.getSupervisorName() + " " + a.getProductCode() + " " + a.getProductName() + " "
                    + a.getWarehouseName() + " " + a.getShiftName() + " " + a.getInvoiceNumber() + " " + a.getNotes())
                    .toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            filtered.add(a);
        }
        filtered.sort(Comparator.comparing((ProductionAudit a) -> a.getAuditDate() + " " + a.getAuditTime()).reversed());
        return filtered;
    }

    public ProductionAudit getById(String id) {
        return audits.loadAll().stream().filter(a -> a.getId().equals(id)).findFirst().orElse(null);
    }

    public ProductionAudit create(ProductionAudit input) {
        AppConfig cfg = config.get();
        enrichAndValidate(input, cfg);
        String nowIso = Instant.now().toString();
        input.setId("aud_" + UUID.randomUUID().toString().substring(0, 8));
        input.setCreatedAt(nowIso);
        input.setUpdatedAt(nowIso);

        List<ProductionAudit> list = audits.loadAll();
        list.add(input);
        audits.saveAll(list);
        return input;
    }

    public ProductionAudit update(String id, ProductionAudit input) {
        AppConfig cfg = config.get();
        List<ProductionAudit> list = audits.loadAll();
        int idx = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(id)) { idx = i; break; }
        }
        if (idx < 0) throw new BusinessException("السجل غير موجود: " + id);

        ProductionAudit existing = list.get(idx);
        input.setId(id);
        input.setCreatedAt(existing.getCreatedAt());
        if (input.getInvoiceImagePath().isBlank() && !existing.getInvoiceImagePath().isBlank() && input.isHasDispatch()) {
            input.setInvoiceImagePath(existing.getInvoiceImagePath());
        }
        enrichAndValidate(input, cfg);
        input.setUpdatedAt(Instant.now().toString());
        list.set(idx, input);
        audits.saveAll(list);
        return input;
    }

    public boolean delete(String id) {
        List<ProductionAudit> list = audits.loadAll();
        boolean removed = list.removeIf(a -> a.getId().equals(id));
        if (removed) audits.saveAll(list);
        return removed;
    }

    public String saveInvoiceImage(String fileName, String base64) {
        return invoices.saveBase64(fileName, base64, config.get().getMaxInvoiceSizeMb());
    }

    /**
     * يستورد حزمة ZIP صادرة من الواجهة (GitHub Pages / localStorage):
     * - audits.json: سجلات التدقيق
     * - master-data.json: المشرفون، الموديلات، المستودعات، الورديات (اختياري)
     * - invoices/*: صور إثبات الفواتير
     */
    public ZipImportResult importZip(byte[] zipBytes) {
        if (zipBytes == null || zipBytes.length == 0) {
            throw new BusinessException("ملف ZIP فارغ.");
        }
        AppConfig cfg = config.get();
        ZipImportResult result = new ZipImportResult();
        String auditsJson = null;
        String masterJson = null;
        Map<String, String> savedImageMap = new HashMap<>(); // zipPath -> storedRelativePath

        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) { zis.closeEntry(); continue; }
                String name = entry.getName().replace('\\', '/').replaceAll("^/+", "");
                if (name.contains("..")) {
                    result.getWarnings().add("تم تجاهل مسار غير آمن: " + name);
                    zis.closeEntry();
                    continue;
                }
                byte[] data = readEntryBytes(zis);
                String lower = name.toLowerCase(Locale.ROOT);
                if (lower.equals("audits.json") || lower.endsWith("/audits.json")) {
                    auditsJson = new String(data, StandardCharsets.UTF_8);
                } else if (lower.equals("master-data.json") || lower.endsWith("/master-data.json")) {
                    masterJson = new String(data, StandardCharsets.UTF_8);
                } else if (lower.startsWith("invoices/") && isImageExt(lower)) {
                    String stored = invoices.saveRawBytes(name, data, cfg.getMaxInvoiceSizeMb());
                    savedImageMap.put(name, stored);
                    savedImageMap.put(lower, stored);
                    result.setImagesSaved(result.getImagesSaved() + 1);
                }
                zis.closeEntry();
            }
        } catch (IOException ex) {
            throw new BusinessException("تعذرت قراءة ملف ZIP: " + ex.getMessage(), ex);
        }

        if (masterJson != null && !masterJson.isBlank()) {
            importMasterData(masterJson, result);
        }

        if (auditsJson == null || auditsJson.isBlank()) {
            throw new BusinessException("ملف ZIP لا يحتوي على audits.json.");
        }

        List<Object> incomingList = Json.list(Json.parse(auditsJson));
        List<ProductionAudit> existingList = audits.loadAll();
        Map<String, Integer> indexById = new HashMap<>();
        for (int i = 0; i < existingList.size(); i++) {
            indexById.put(existingList.get(i).getId(), i);
        }

        String nowIso = Instant.now().toString();
        for (Object item : incomingList) {
            try {
                Map<String, Object> m = Json.map(item);
                ProductionAudit a = auditFromMap(m);
                if (a.getId().isBlank()) a.setId("aud_" + UUID.randomUUID().toString().substring(0, 8));

                // Map zip invoice path to stored path in images/invoices/YYYY-MM/
                String imgRef = a.getInvoiceImagePath().replace('\\', '/').replaceAll("^/+", "");
                if (!imgRef.isBlank()) {
                    String mapped = savedImageMap.get(imgRef);
                    if (mapped == null) mapped = savedImageMap.get(imgRef.toLowerCase(Locale.ROOT));
                    if (mapped != null) a.setInvoiceImagePath(mapped);
                }
                for (DispatchInvoice d : a.getDispatches()) {
                    String dRef = d.getInvoiceImagePath().replace('\\', '/').replaceAll("^/+", "");
                    if (!dRef.isBlank()) {
                        String mapped = savedImageMap.get(dRef);
                        if (mapped == null) mapped = savedImageMap.get(dRef.toLowerCase(Locale.ROOT));
                        if (mapped != null) d.setInvoiceImagePath(mapped);
                    }
                }

                enrichAndValidate(a, cfg);
                if (a.getCreatedAt().isBlank()) a.setCreatedAt(nowIso);
                a.setUpdatedAt(nowIso);

                Integer existingIdx = indexById.get(a.getId());
                if (existingIdx != null) {
                    existingList.set(existingIdx, a);
                    result.setAuditsUpdated(result.getAuditsUpdated() + 1);
                } else {
                    indexById.put(a.getId(), existingList.size());
                    existingList.add(a);
                    result.setAuditsAdded(result.getAuditsAdded() + 1);
                }
            } catch (Exception ex) {
                result.getWarnings().add("تعذر استيراد سجل: " + ex.getMessage());
            }
        }

        audits.saveAll(existingList);
        return result;
    }

    private void importMasterData(String masterJson, ZipImportResult result) {
        Map<String, Object> root = Json.map(Json.parse(masterJson));
        var existingSups = master.listSupervisors();
        for (Object o : Json.list(root.get("supervisors"))) {
            Map<String, Object> m = Json.map(o);
            String id = Json.str(m, "id", "");
            String name = Json.str(m, "name", "");
            if (name.isBlank()) continue;
            if (existingSups.stream().noneMatch(x -> (!id.isBlank() && x.getId().equals(id)) || x.getName().equalsIgnoreCase(name))) {
                var s = new Supervisor(id, name, Json.str(m, "role", "مشرف إنتاج"), Json.str(m, "phone", ""), true);
                existingSups.add(master.upsertSupervisor(s));
                result.setMasterAdded(result.getMasterAdded() + 1);
            }
        }
        var existingProds = master.listProducts();
        for (Object o : Json.list(root.get("products"))) {
            Map<String, Object> m = Json.map(o);
            String id = Json.str(m, "id", "");
            String code = Json.str(m, "code", "");
            String name = Json.str(m, "name", "");
            if (name.isBlank() || code.isBlank()) continue;
            if (existingProds.stream().noneMatch(x -> (!id.isBlank() && x.getId().equals(id)) || x.getCode().equalsIgnoreCase(code))) {
                var p = new ProductModel(id, code, name, Json.str(m, "category", ""), Json.str(m, "unit", "قطعة"), true);
                existingProds.add(master.upsertProduct(p));
                result.setMasterAdded(result.getMasterAdded() + 1);
            }
        }
        var existingWhs = master.listWarehouses();
        for (Object o : Json.list(root.get("warehouses"))) {
            Map<String, Object> m = Json.map(o);
            String id = Json.str(m, "id", "");
            String name = Json.str(m, "name", "");
            if (name.isBlank()) continue;
            if (existingWhs.stream().noneMatch(x -> (!id.isBlank() && x.getId().equals(id)) || x.getName().equalsIgnoreCase(name))) {
                var w = new Warehouse(id, name, Json.str(m, "location", ""), Json.str(m, "keeper", ""), true);
                existingWhs.add(master.upsertWarehouse(w));
                result.setMasterAdded(result.getMasterAdded() + 1);
            }
        }
        var existingShifts = master.listShifts();
        for (Object o : Json.list(root.get("shifts"))) {
            Map<String, Object> m = Json.map(o);
            String id = Json.str(m, "id", "");
            String name = Json.str(m, "name", "");
            if (name.isBlank()) continue;
            if (existingShifts.stream().noneMatch(x -> (!id.isBlank() && x.getId().equals(id)) || x.getName().equalsIgnoreCase(name))) {
                var sh = new ShiftDef(id, name, Json.str(m, "startTime", "08:00"), Json.str(m, "endTime", "16:00"), Json.str(m, "color", "#6d191b"), true);
                existingShifts.add(master.upsertShift(sh));
                result.setMasterAdded(result.getMasterAdded() + 1);
            }
        }
    }

    private static ProductionAudit auditFromMap(Map<String, Object> m) {
        ProductionAudit a = new ProductionAudit();
        a.setId(Json.str(m, "id", ""));
        a.setAuditDate(Json.str(m, "auditDate", ""));
        a.setAuditTime(Json.str(m, "auditTime", ""));
        a.setShiftId(Json.str(m, "shiftId", ""));
        a.setShiftName(Json.str(m, "shiftName", ""));
        a.setSupervisorId(Json.str(m, "supervisorId", ""));
        a.setSupervisorName(Json.str(m, "supervisorName", ""));
        a.setProductId(Json.str(m, "productId", ""));
        a.setProductCode(Json.str(m, "productCode", ""));
        a.setProductName(Json.str(m, "productName", ""));
        a.setUnit(Json.str(m, "unit", "قطعة"));
        a.setProducedQty(Json.integer(m, "producedQty", 0));
        a.setHasDispatch(Json.bool(m, "hasDispatch", false));
        a.setWarehouseId(Json.str(m, "warehouseId", ""));
        a.setWarehouseName(Json.str(m, "warehouseName", ""));
        a.setDispatchedQty(Json.integer(m, "dispatchedQty", 0));
        a.setInvoiceNumber(Json.str(m, "invoiceNumber", ""));
        a.setInvoiceImagePath(Json.str(m, "invoiceImagePath", ""));
        List<DispatchInvoice> dispatches = new ArrayList<>();
        for (Object dObj : Json.list(m.get("dispatches"))) {
            Map<String, Object> dm = Json.map(dObj);
            dispatches.add(new DispatchInvoice(
                Json.str(dm, "warehouseId", ""),
                Json.str(dm, "warehouseName", ""),
                Json.integer(dm, "qty", 0),
                Json.str(dm, "invoiceNumber", ""),
                Json.str(dm, "invoiceImagePath", "")
            ));
        }
        a.setDispatches(dispatches);
        a.setNotes(Json.str(m, "notes", ""));
        a.setCreatedAt(Json.str(m, "createdAt", ""));
        a.setUpdatedAt(Json.str(m, "updatedAt", ""));
        Map<String, String> cf = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : Json.map(m.get("customFields")).entrySet()) {
            cf.put(e.getKey(), e.getValue() == null ? "" : String.valueOf(e.getValue()));
        }
        a.setCustomFields(cf);
        return a;
    }

    private static byte[] readEntryBytes(ZipInputStream zis) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = zis.read(buf)) >= 0) bos.write(buf, 0, n);
        return bos.toByteArray();
    }

    private static boolean isImageExt(String lowerName) {
        return lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")
            || lowerName.endsWith(".png") || lowerName.endsWith(".webp");
    }

    public AuditSummary summarize(Map<String, String> filters) {
        List<ProductionAudit> rows = list(filters);
        AuditSummary s = new AuditSummary();
        Map<String, AuditSummary.GroupRow> byProd = new LinkedHashMap<>();
        Map<String, AuditSummary.GroupRow> byWh = new LinkedHashMap<>();
        Map<String, AuditSummary.GroupRow> byShift = new LinkedHashMap<>();
        Map<String, AuditSummary.GroupRow> bySup = new LinkedHashMap<>();

        int totalP = 0, totalD = 0, dispatchCnt = 0, invCnt = 0;
        for (ProductionAudit a : rows) {
            int p = a.getProducedQty();
            int d = a.isHasDispatch() ? a.getDispatchedQty() : 0;
            totalP += p;
            totalD += d;
            if (a.isHasDispatch()) dispatchCnt++;
            if (!a.getInvoiceImagePath().isBlank()) invCnt++;

            String pKey = a.getProductId().isEmpty() ? a.getProductCode() : a.getProductId();
            String pLabel = (a.getProductCode() + " - " + a.getProductName()).trim();
            byProd.computeIfAbsent(pKey, k -> new AuditSummary.GroupRow(k, pLabel)).add(p, d);

            if (a.isHasDispatch()) {
                if (a.getDispatches() != null && !a.getDispatches().isEmpty()) {
                    for (DispatchInvoice disp : a.getDispatches()) {
                        String wKey = disp.getWarehouseId().isEmpty() ? disp.getWarehouseName() : disp.getWarehouseId();
                        String wLabel = disp.getWarehouseName().isEmpty() ? "غير محدد" : disp.getWarehouseName();
                        byWh.computeIfAbsent(wKey, k -> new AuditSummary.GroupRow(k, wLabel)).add(p, disp.getQty());
                    }
                } else {
                    String wKey = a.getWarehouseId().isEmpty() ? a.getWarehouseName() : a.getWarehouseId();
                    byWh.computeIfAbsent(wKey, k -> new AuditSummary.GroupRow(k, a.getWarehouseName().isEmpty() ? "غير محدد" : a.getWarehouseName())).add(p, d);
                }
            }

            String shKey = a.getShiftId().isEmpty() ? a.getShiftName() : a.getShiftId();
            byShift.computeIfAbsent(shKey, k -> new AuditSummary.GroupRow(k, a.getShiftName().isEmpty() ? "غير محدد" : a.getShiftName())).add(p, d);

            String suKey = a.getSupervisorId().isEmpty() ? a.getSupervisorName() : a.getSupervisorId();
            bySup.computeIfAbsent(suKey, k -> new AuditSummary.GroupRow(k, a.getSupervisorName().isEmpty() ? "غير محدد" : a.getSupervisorName())).add(p, d);
        }

        s.setTotalAudits(rows.size());
        s.setTotalProduced(totalP);
        s.setTotalDispatched(totalD);
        s.setTotalRemaining(totalP - totalD);
        s.setDispatchCount(dispatchCnt);
        s.setInvoicesCount(invCnt);
        s.setByProduct(new ArrayList<>(byProd.values()));
        s.setByWarehouse(new ArrayList<>(byWh.values()));
        s.setByShift(new ArrayList<>(byShift.values()));
        s.setBySupervisor(new ArrayList<>(bySup.values()));
        return s;
    }

    public String exportCsv(Map<String, String> filters) {
        List<ProductionAudit> rows = list(filters);
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("المعرف,التاريخ,الساعة,فترة الدوام,المشرف,رمز الموديل,اسم المنتج,الوحدة,الكمية المنتجة,تم إخراج؟,المستودع,الكمية المصدّرة,المتبقي بالمصنع,رقم الفاتورة,مسار صورة الفاتورة,ملاحظات\n");
        for (ProductionAudit a : rows) {
            sb.append(csv(a.getId())).append(',')
              .append(csv(a.getAuditDate())).append(',')
              .append(csv(a.getAuditTime())).append(',')
              .append(csv(a.getShiftName())).append(',')
              .append(csv(a.getSupervisorName())).append(',')
              .append(csv(a.getProductCode())).append(',')
              .append(csv(a.getProductName())).append(',')
              .append(csv(a.getUnit())).append(',')
              .append(a.getProducedQty()).append(',')
              .append(a.isHasDispatch() ? "نعم" : "لا").append(',')
              .append(csv(a.getWarehouseName())).append(',')
              .append(a.isHasDispatch() ? a.getDispatchedQty() : 0).append(',')
              .append(a.getRemainingQty()).append(',')
              .append(csv(a.getInvoiceNumber())).append(',')
              .append(csv(a.getInvoiceImagePath())).append(',')
              .append(csv(a.getNotes())).append('\n');
        }
        return sb.toString();
    }

    private void enrichAndValidate(ProductionAudit a, AppConfig cfg) {
        if (a == null) throw new BusinessException("بيانات التدقيق مطلوبة.");
        if (a.getAuditDate().isBlank()) a.setAuditDate(LocalDate.now().toString());
        if (a.getAuditTime().isBlank()) a.setAuditTime(LocalTime.now().format(TIME_FMT));

        if (a.getProducedQty() < 0) throw new BusinessException("الكمية المنتجة لا يمكن أن تكون سالبة.");

        // Supervisor lookup
        Supervisor sup = master.listSupervisors().stream()
            .filter(x -> (!a.getSupervisorId().isBlank() && x.getId().equals(a.getSupervisorId()))
                      || (!a.getSupervisorName().isBlank() && x.getName().equalsIgnoreCase(a.getSupervisorName())))
            .findFirst().orElse(null);
        if (sup != null) {
            a.setSupervisorId(sup.getId());
            a.setSupervisorName(sup.getName());
        } else if (a.getSupervisorName().isBlank()) {
            throw new BusinessException("يرجى اختيار المشرف أو كتابة اسمه.");
        }

        // Product lookup
        ProductModel prod = master.listProducts().stream()
            .filter(x -> (!a.getProductId().isBlank() && x.getId().equals(a.getProductId()))
                      || (!a.getProductCode().isBlank() && x.getCode().equalsIgnoreCase(a.getProductCode())))
            .findFirst().orElse(null);
        if (prod != null) {
            a.setProductId(prod.getId());
            a.setProductCode(prod.getCode());
            a.setProductName(prod.getName());
            if (a.getUnit().isBlank()) a.setUnit(prod.getUnit());
        } else if (a.getProductCode().isBlank() && a.getProductName().isBlank()) {
            throw new BusinessException("يرجى اختيار الموديل/المنتج.");
        }
        if (a.getUnit().isBlank()) a.setUnit(cfg.getDefaultUnit());

        // Shift lookup
        ShiftDef shift = master.listShifts().stream()
            .filter(x -> (!a.getShiftId().isBlank() && x.getId().equals(a.getShiftId()))
                      || (!a.getShiftName().isBlank() && x.getName().equalsIgnoreCase(a.getShiftName())))
            .findFirst().orElse(null);
        if (shift != null) {
            a.setShiftId(shift.getId());
            a.setShiftName(shift.getName());
        } else if (a.getShiftName().isBlank()) {
            throw new BusinessException("يرجى تحديد فترة الدوام.");
        }

        // Dispatch validation (supports single legacy fields or multiple dispatches[])
        if (a.isHasDispatch()) {
            var allWh = master.listWarehouses();
            if (a.getDispatches() != null && !a.getDispatches().isEmpty()) {
                int sumQty = 0;
                List<String> whNames = new ArrayList<>();
                List<String> invNums = new ArrayList<>();
                for (DispatchInvoice d : a.getDispatches()) {
                    Warehouse wh = allWh.stream()
                        .filter(x -> (!d.getWarehouseId().isBlank() && x.getId().equals(d.getWarehouseId()))
                                  || (!d.getWarehouseName().isBlank() && x.getName().equalsIgnoreCase(d.getWarehouseName())))
                        .findFirst().orElse(null);
                    if (wh != null) {
                        d.setWarehouseId(wh.getId());
                        d.setWarehouseName(wh.getName());
                    } else if (d.getWarehouseName().isBlank()) {
                        throw new BusinessException("كل فاتورة تصدير يجب أن تحدد المستودع.");
                    }
                    if (d.getQty() <= 0) {
                        throw new BusinessException("الكمية المصدّرة في كل فاتورة يجب أن تكون أكبر من صفر.");
                    }
                    if (cfg.isRequireInvoiceImageOnDispatch() && d.getInvoiceImagePath().isBlank()) {
                        throw new BusinessException("إرفاق صورة الفاتورة إلزامي لكل فاتورة تصدير.");
                    }
                    sumQty += d.getQty();
                    if (!whNames.contains(d.getWarehouseName())) whNames.add(d.getWarehouseName());
                    if (!d.getInvoiceNumber().isBlank()) invNums.add(d.getInvoiceNumber());
                }
                a.setDispatchedQty(sumQty);
                a.setWarehouseId(a.getDispatches().get(0).getWarehouseId());
                a.setWarehouseName(String.join("، ", whNames));
                a.setInvoiceNumber(String.join("، ", invNums));
                if (a.getInvoiceImagePath().isBlank()) {
                    a.setInvoiceImagePath(a.getDispatches().stream()
                        .map(DispatchInvoice::getInvoiceImagePath)
                        .filter(p -> !p.isBlank()).findFirst().orElse(""));
                }
            } else {
                Warehouse wh = allWh.stream()
                    .filter(x -> (!a.getWarehouseId().isBlank() && x.getId().equals(a.getWarehouseId()))
                              || (!a.getWarehouseName().isBlank() && x.getName().equalsIgnoreCase(a.getWarehouseName())))
                    .findFirst().orElse(null);
                if (wh != null) {
                    a.setWarehouseId(wh.getId());
                    a.setWarehouseName(wh.getName());
                } else if (a.getWarehouseName().isBlank()) {
                    throw new BusinessException("عند وجود إخراج للمستودع يجب تحديد المستودع.");
                }
                if (a.getDispatchedQty() <= 0) {
                    throw new BusinessException("الكمية المصدّرة للمستودع يجب أن تكون أكبر من صفر.");
                }
                if (cfg.isRequireInvoiceImageOnDispatch() && a.getInvoiceImagePath().isBlank()) {
                    throw new BusinessException("إرفاق صورة الفاتورة إلزامي عند الإخراج للمستودع.");
                }
            }
            if (!cfg.isAllowDispatchExceedProduced() && a.getDispatchedQty() > a.getProducedQty()) {
                throw new BusinessException("إجمالي الكمية المصدّرة لا يمكن أن يتجاوز الكمية المنتجة (يمكن تغيير هذا الشرط من الإعدادات).");
            }
        } else {
            a.setWarehouseId("");
            a.setWarehouseName("");
            a.setDispatchedQty(0);
            a.setInvoiceNumber("");
            a.setInvoiceImagePath("");
            a.setDispatches(new ArrayList<>());
        }

        // Required custom fields validation
        for (CustomFieldDef cf : cfg.getCustomFields()) {
            if (!cf.isRequired()) continue;
            String val = a.getCustomFields().getOrDefault(cf.getKey(), "");
            if (val == null || val.isBlank()) {
                throw new BusinessException("الحقل المخصص مطلوب: " + cf.getLabel());
            }
        }
    }

    private static String f(Map<String, String> m, String key) {
        if (m == null) return "";
        String v = m.get(key);
        return v == null ? "" : v.trim();
    }

    private static String csv(String s) {
        if (s == null) return "";
        String t = s.replace("\"", "\"\"");
        if (t.contains(",") || t.contains("\n") || t.contains("\r") || t.contains("\"")) {
            return "\"" + t + "\"";
        }
        return t;
    }
}
