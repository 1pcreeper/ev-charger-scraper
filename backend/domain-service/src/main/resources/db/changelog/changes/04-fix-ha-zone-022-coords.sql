--liquibase formatted sql

--changeset evboy:04-fix-ha-zone-022-coords contextFilter:!no-postgis
UPDATE ev_boy_ha_zones
SET name = 'HA_葵涌_高盛臺停車場',
    latitude = 22.362248,
    longitude = 114.128537,
    updated_at = CURRENT_TIMESTAMP
WHERE zone_code = '022';
