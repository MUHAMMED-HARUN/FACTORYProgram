package env.shared.entities;

import java.util.ArrayList;
import java.util.List;

/** نتيجة استيراد حزمة ZIP (سجلات التدقيق + صور الفواتير + البيانات الأساسية). */
public class ZipImportResult {
    private int auditsAdded;
    private int auditsUpdated;
    private int imagesSaved;
    private int masterAdded;
    private List<String> warnings = new ArrayList<>();

    public int getAuditsAdded() { return auditsAdded; }
    public void setAuditsAdded(int auditsAdded) { this.auditsAdded = auditsAdded; }
    public int getAuditsUpdated() { return auditsUpdated; }
    public void setAuditsUpdated(int auditsUpdated) { this.auditsUpdated = auditsUpdated; }
    public int getImagesSaved() { return imagesSaved; }
    public void setImagesSaved(int imagesSaved) { this.imagesSaved = imagesSaved; }
    public int getMasterAdded() { return masterAdded; }
    public void setMasterAdded(int masterAdded) { this.masterAdded = masterAdded; }
    public List<String> getWarnings() { return warnings; }
    public void setWarnings(List<String> warnings) { this.warnings = warnings == null ? new ArrayList<>() : new ArrayList<>(warnings); }
}
