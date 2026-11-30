CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION postgis;

DROP TABLE IF EXISTS ev_boy_search_charger_snapshots CASCADE;
DROP TABLE IF EXISTS ev_boy_search_spot_snapshots CASCADE;
DROP TABLE IF EXISTS ev_boy_searches CASCADE;
DROP TABLE IF EXISTS ev_boy_chargers CASCADE;
DROP TABLE IF EXISTS ev_boy_spots CASCADE;
DROP TABLE IF EXISTS ev_boy_areas CASCADE;
DROP TABLE IF EXISTS abstract_auditable_entity CASCADE;

DROP TYPE IF EXISTS search_status CASCADE;

CREATE TYPE search_status AS ENUM ('PENDING', 'PROCESSING', 'READY', 'FAILED');

CREATE TABLE abstract_auditable_entity (
  id SERIAL PRIMARY KEY,
  created_at TIMESTAMP DEFAULT now(),
  updated_at TIMESTAMP
);

CREATE TABLE ev_boy_areas (
    id SERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
   	is_active BOOLEAN DEFAULT TRUE
) INHERITS (abstract_auditable_entity);

CREATE TABLE ev_boy_spots (
    id SERIAL PRIMARY KEY,
    name TEXT NOT NULL,
	geom GEOMETRY(Point, 4326),
	area_id INTEGER NOT NULL,
	address TEXT,
	parking_instructions TEXT,
	charger_address_with_parking_instructions TEXT,
   	is_active BOOLEAN DEFAULT TRUE,
	FOREIGN KEY (area_id) REFERENCES ev_boy_areas(id) ON DELETE CASCADE,
	UNIQUE(geom,name)
) INHERITS (abstract_auditable_entity);

CREATE TABLE ev_boy_chargers (
    id SERIAL PRIMARY KEY,
	spot_id INTEGER NOT NULL,
	web_id TEXT UNIQUE NOT NULL,
   	is_active BOOLEAN DEFAULT TRUE,
	FOREIGN KEY (spot_id) REFERENCES ev_boy_spots(id) ON DELETE CASCADE
) INHERITS (abstract_auditable_entity);

CREATE TABLE ev_boy_searches (
    id SERIAL PRIMARY KEY,
    search_at TIMESTAMP UNIQUE DEFAULT now(),
	status search_status DEFAULT 'PENDING',
   	is_active BOOLEAN DEFAULT TRUE
) INHERITS (abstract_auditable_entity);

CREATE TABLE ev_boy_search_spot_snapshots (
    id SERIAL PRIMARY KEY,
    search_id INTEGER NOT NULL,
	spot_id INTEGER NOT NULL,
	latitude_map_display TEXT,
	longitude_map_display TEXT,
	free_or_paid_description TEXT,
	paid_fee_description TEXT,
	is_free_parking_when_charging BOOLEAN,
	is_paid_charge_exist BOOLEAN,
	is_free_charge_exist BOOLEAN,
   	is_active BOOLEAN DEFAULT TRUE,
	FOREIGN KEY (search_id) REFERENCES ev_boy_searches(id) ON DELETE CASCADE,
	FOREIGN KEY (spot_id) REFERENCES ev_boy_spots(id) ON DELETE CASCADE,
	UNIQUE(search_id,spot_id)
) INHERITS (abstract_auditable_entity);

CREATE TABLE ev_boy_search_charger_snapshots (
    id SERIAL PRIMARY KEY,
    search_id INTEGER NOT NULL,
	charger_id INTEGER NOT NULL,
	actual_charging_status TEXT,
	service_provider TEXT,
	parking_lot TEXT,
	charger_type TEXT,
	charging_fee NUMERIC(10,10),
	charging_fee_unit TEXT,
	charging_power_kw NUMERIC(10,10),
	is_fake_available_status BOOLEAN DEFAULT FALSE,
	is_available BOOLEAN NOT NULL,
   	is_active BOOLEAN DEFAULT TRUE,
	FOREIGN KEY (search_id) REFERENCES ev_boy_searches(id) ON DELETE CASCADE,
	FOREIGN KEY (charger_id) REFERENCES ev_boy_chargers(id) ON DELETE CASCADE,
	UNIQUE(search_id,charger_id)
) INHERITS (abstract_auditable_entity);