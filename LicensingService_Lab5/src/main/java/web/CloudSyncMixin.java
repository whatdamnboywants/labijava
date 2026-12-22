package web;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

// Имена из JSON действуют только в веб-слое. Класс CloudSync остаётся без изменений.
abstract class CloudSyncMixin {
    @JsonCreator
    CloudSyncMixin(@JsonProperty(value = "name", required = true) String syncPlanName,
                   @JsonProperty(value = "price", required = true) double baseSyncPrice) {}

    @JsonProperty("name") abstract String getSyncPlanName();
    @JsonProperty("price") abstract double getBaseSyncPrice();
}
