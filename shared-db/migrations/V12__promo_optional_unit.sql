-- V12__promo_optional_unit.sql — Izinkan promo.unit_id bernilai NULL (berlaku lintas Semua Unit)

ALTER TABLE promo ALTER COLUMN unit_id DROP NOT NULL;
