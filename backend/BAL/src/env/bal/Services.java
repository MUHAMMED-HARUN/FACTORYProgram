package env.bal;

import env.dal.AuditRepository;
import env.dal.ConfigRepository;
import env.dal.DataPaths;
import env.dal.InvoiceStorageRepository;
import env.dal.MasterDataRepository;

import java.nio.file.Path;

/** نقطة تجميع الخدمات لطبقة الواجهة/الـ API. */
public final class Services {
    public final DataPaths paths;
    public final ConfigService config;
    public final MasterDataService master;
    public final AuditService audits;

    public Services(Path root) {
        this.paths = new DataPaths(root);
        this.config = new ConfigService(new ConfigRepository(paths));
        this.master = new MasterDataService(new MasterDataRepository(paths));
        this.audits = new AuditService(new AuditRepository(paths), master, config, new InvoiceStorageRepository(paths));
    }
}
