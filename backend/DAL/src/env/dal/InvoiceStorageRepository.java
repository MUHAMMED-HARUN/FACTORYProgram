package env.dal;

import env.shared.exceptions.BusinessException;
import env.shared.exceptions.DataAccessException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** حفظ صور إثبات الفواتير داخل images/invoices/YYYY-MM/ بأمان. */
public final class InvoiceStorageRepository {
    private static final Set<String> ALLOWED_EXT = Set.of("jpg", "jpeg", "png", "webp");
    private final DataPaths paths;

    public InvoiceStorageRepository(DataPaths paths) {
        this.paths = paths;
    }

    public String saveBase64(String fileName, String dataUrlOrBase64, int maxSizeMb) {
        if (dataUrlOrBase64 == null || dataUrlOrBase64.isBlank()) {
            throw new BusinessException("بيانات صورة الفاتورة فارغة.");
        }
        String raw = dataUrlOrBase64.trim();
        String ext = extractExt(fileName, raw);
        int comma = raw.indexOf(',');
        if (raw.startsWith("data:") && comma >= 0) {
            raw = raw.substring(comma + 1);
        }

        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(raw.replaceAll("\\s+", ""));
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("صيغة صورة الفاتورة غير صالحة (Base64).");
        }

        long maxBytes = Math.max(1, maxSizeMb) * 1024L * 1024L;
        if (bytes.length == 0) throw new BusinessException("ملف الصورة فارغ.");
        if (bytes.length > maxBytes) {
            throw new BusinessException("حجم الصورة يتجاوز الحد المسموح (" + maxSizeMb + " MB).");
        }

        String monthFolder = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        String storedName = "inv_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext;
        Path dir = paths.invoicesDir().resolve(monthFolder);
        Path target = dir.resolve(storedName).normalize();
        if (!target.startsWith(paths.invoicesDir().normalize())) {
            throw new BusinessException("مسار ملف غير مسموح به.");
        }

        try {
            Files.createDirectories(dir);
            Files.write(target, bytes);
        } catch (IOException ex) {
            throw new DataAccessException("تعذر حفظ صورة الفاتورة.", ex);
        }

        return "images/invoices/" + monthFolder + "/" + storedName;
    }

    public String saveRawBytes(String fileName, byte[] bytes, int maxSizeMb) {
        if (bytes == null || bytes.length == 0) {
            throw new BusinessException("ملف الصورة فارغ.");
        }
        long maxBytes = Math.max(1, maxSizeMb) * 1024L * 1024L;
        if (bytes.length > maxBytes) {
            throw new BusinessException("حجم الصورة يتجاوز الحد المسموح (" + maxSizeMb + " MB).");
        }
        String ext = extractExt(fileName, "");
        String monthFolder = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        String baseName = sanitizeBase(fileName);
        String storedName = (baseName.isEmpty() ? "inv_" + System.currentTimeMillis() : baseName)
            + "_" + UUID.randomUUID().toString().substring(0, 6) + "." + ext;
        Path dir = paths.invoicesDir().resolve(monthFolder);
        Path target = dir.resolve(storedName).normalize();
        if (!target.startsWith(paths.invoicesDir().normalize())) {
            throw new BusinessException("مسار ملف غير مسموح به.");
        }
        try {
            Files.createDirectories(dir);
            Files.write(target, bytes);
        } catch (IOException ex) {
            throw new DataAccessException("تعذر حفظ صورة الفاتورة.", ex);
        }
        return "images/invoices/" + monthFolder + "/" + storedName;
    }

    private static String sanitizeBase(String fileName) {
        if (fileName == null) return "";
        String n = fileName.replace('\\', '/');
        if (n.contains("/")) n = n.substring(n.lastIndexOf('/') + 1);
        if (n.contains(".")) n = n.substring(0, n.lastIndexOf('.'));
        return n.replaceAll("[^a-zA-Z0-9_-]", "_").replaceAll("_+", "_");
    }

    private static String extractExt(String fileName, String dataUrl) {
        if (dataUrl.startsWith("data:image/")) {
            int semi = dataUrl.indexOf(';');
            if (semi > 11) {
                String mime = dataUrl.substring(11, semi).toLowerCase(Locale.ROOT);
                if (mime.equals("jpeg")) return "jpg";
                if (ALLOWED_EXT.contains(mime)) return mime;
            }
        }
        if (fileName != null && fileName.contains(".")) {
            String e = fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
            if (e.equals("jpeg")) return "jpg";
            if (ALLOWED_EXT.contains(e)) return e;
        }
        return "jpg";
    }
}
