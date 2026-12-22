package model;

import exception.InvalidSubscriptionException;

public class CloudSync {
    private final String syncPlanName;
    private final double baseSyncPrice;

    public CloudSync(String syncPlanName, double baseSyncPrice) {
        if (syncPlanName == null || syncPlanName.isBlank()) {
            throw new InvalidSubscriptionException("Название облачного тарифа не может быть пустым");
        }
        if (!Double.isFinite(baseSyncPrice) || baseSyncPrice < 0) {
            throw new InvalidSubscriptionException("Цена облачной синхронизации не может быть отрицательной");
        }
        this.syncPlanName = syncPlanName;
        this.baseSyncPrice = baseSyncPrice;
    }

    public String getSyncPlanName() {
        return syncPlanName;
    }

    public double getBaseSyncPrice() {
        return baseSyncPrice;
    }
}
