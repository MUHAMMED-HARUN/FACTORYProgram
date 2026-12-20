package env.bal;

import env.dal.ConfigRepository;
import env.shared.entities.AppConfig;
import env.shared.entities.CustomFieldDef;
import env.shared.exceptions.BusinessException;

import java.util.HashSet;
import java.util.Set;

public final class ConfigService {
    private final ConfigRepository repo;

    public ConfigService(ConfigRepository repo) {
        this.repo = repo;
    }

    public AppConfig get() {
        return repo.load();
    }

    public AppConfig update(AppConfig next) {
        if (next == null) throw new BusinessException("بيانات الإعدادات مطلوبة.");
        Set<String> seen = new HashSet<>();
        for (CustomFieldDef f : next.getCustomFields()) {
            if (f.getKey().isBlank()) throw new BusinessException("مفتاح الحقل المخصص مطلوب.");
            if (!f.getKey().matches("^[a-zA-Z_][a-zA-Z0-9_]*$")) {
                throw new BusinessException("مفتاح الحقل المخصص يجب أن يحتوي حروف إنجليزية وأرقام فقط: " + f.getKey());
            }
            if (f.getLabel().isBlank()) throw new BusinessException("اسم الحقل المخصص مطلوب: " + f.getKey());
            if (!seen.add(f.getKey().toLowerCase())) {
                throw new BusinessException("مفتاح الحقل المخصص مكرر: " + f.getKey());
            }
        }
        repo.save(next);
        return next;
    }
}
