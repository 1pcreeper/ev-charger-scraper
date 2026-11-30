"""init_schema

Revision ID: beb38983cddc
Revises: 
Create Date: 2026-07-08 04:01:47.328481

"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


# revision identifiers, used by Alembic.
revision: str = 'beb38983cddc'
down_revision: Union[str, Sequence[str], None] = None
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    """Upgrade schema."""
    op.execute("""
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
               
        CREATE TABLE ev_boy_service_providers (
            id SERIAL PRIMARY KEY,
            name VARCHAR(255) NOT NULL,
            key VARCHAR(255) UNIQUE NOT NULL,
            is_active BOOLEAN DEFAULT TRUE
        ) INHERITS (abstract_auditable_entity);

        CREATE TABLE ev_boy_spots (
            id SERIAL PRIMARY KEY,
            name TEXT NOT NULL,
            geom GEOMETRY(Point, 4326) NOT NULL,
            area_id INTEGER,
            address TEXT,
            service_provider_id INTEGER,
            parking_instructions TEXT,
            charger_address_with_parking_instructions TEXT,
            is_active BOOLEAN DEFAULT TRUE,
            FOREIGN KEY (area_id) REFERENCES ev_boy_areas(id) ON DELETE CASCADE,
            FOREIGN KEY (service_provider_id) REFERENCES ev_boy_service_providers(id) ON DELETE CASCADE,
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
            latitude_map_display NUMERIC(30,10),
            longitude_map_display NUMERIC(30,10),
            station_plug_types TEXT[],
            free_or_paid_description TEXT,
            paid_fee_description TEXT,
            is_free_parking_when_charging BOOLEAN,
            is_paid_charge_exist BOOLEAN,
            is_free_charge_exist BOOLEAN,
            is_active BOOLEAN DEFAULT TRUE,
            FOREIGN KEY (search_id) REFERENCES ev_boy_searches(id) ON DELETE CASCADE,
            FOREIGN KEY (spot_id) REFERENCES ev_boy_spots(id) ON DELETE CASCADE
        ) INHERITS (abstract_auditable_entity);

        CREATE TABLE ev_boy_search_charger_snapshots (
            id SERIAL PRIMARY KEY,
            search_id INTEGER NOT NULL,
            charger_id INTEGER NOT NULL,
            actual_charging_status TEXT,
            parking_lot TEXT,
            charger_type TEXT,
            charging_fee NUMERIC(20,5),
            charging_fee_unit TEXT,
            charging_power_kw NUMERIC(20,5),
            is_fake_available_status BOOLEAN DEFAULT FALSE,
            is_available BOOLEAN NOT NULL,
            is_active BOOLEAN DEFAULT TRUE,
            FOREIGN KEY (search_id) REFERENCES ev_boy_searches(id) ON DELETE CASCADE,
            FOREIGN KEY (charger_id) REFERENCES ev_boy_chargers(id) ON DELETE CASCADE
        ) INHERITS (abstract_auditable_entity);
               
        INSERT INTO ev_boy_areas (name) VALUES ('離島區');
        INSERT INTO ev_boy_areas (name) VALUES ('葵青區');
        INSERT INTO ev_boy_areas (name) VALUES ('北區');
        INSERT INTO ev_boy_areas (name) VALUES ('西貢區');
        INSERT INTO ev_boy_areas (name) VALUES ('沙田區');
        INSERT INTO ev_boy_areas (name) VALUES ('大埔區');
        INSERT INTO ev_boy_areas (name) VALUES ('荃灣區');
        INSERT INTO ev_boy_areas (name) VALUES ('屯門區');
        INSERT INTO ev_boy_areas (name) VALUES ('元朗區');
        INSERT INTO ev_boy_areas (name) VALUES ('九龍城區');
        INSERT INTO ev_boy_areas (name) VALUES ('觀塘區');
        INSERT INTO ev_boy_areas (name) VALUES ('深水埗區');
        INSERT INTO ev_boy_areas (name) VALUES ('黃大仙區');
        INSERT INTO ev_boy_areas (name) VALUES ('油尖旺區');
        INSERT INTO ev_boy_areas (name) VALUES ('中西區');
        INSERT INTO ev_boy_areas (name) VALUES ('東區');
        INSERT INTO ev_boy_areas (name) VALUES ('南區');
        INSERT INTO ev_boy_areas (name) VALUES ('灣仔區');
    """)


def downgrade() -> None:
    """Downgrade schema."""
    op.execute("""
        DROP TABLE IF EXISTS ev_boy_search_charger_snapshots CASCADE;
        DROP TABLE IF EXISTS ev_boy_search_spot_snapshots CASCADE;
        DROP TABLE IF EXISTS ev_boy_searches CASCADE;
        DROP TABLE IF EXISTS ev_boy_chargers CASCADE;
        DROP TABLE IF EXISTS ev_boy_spots CASCADE;
        DROP TABLE IF EXISTS ev_boy_areas CASCADE;
        DROP TABLE IF EXISTS abstract_auditable_entity CASCADE;

        DROP TYPE IF EXISTS search_status CASCADE;
    """)
