-- Representative seed data. Full INEC delimitation dataset is not
-- integrated. LGAs not listed here have no mapping, and Senate/House of
-- Reps races are omitted from those voters' ballots.

-- ---- Lagos State ----
-- Lagos West senatorial district (10 LGAs)
INSERT INTO lga_mapping (id, state, lga, senatorial_district, federal_constituency, created_at) VALUES
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Agege',         'Lagos West',    'Agege',          NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Ajeromi-Ifelodun','Lagos West',  'Ajeromi/Ifelodun',NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Alimosho',      'Lagos West',    'Alimosho',       NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Amuwo-Odofin',  'Lagos West',    'Amuwo-Odofin',   NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Badagry',       'Lagos West',    'Badagry',        NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Ifako-Ijaiye',  'Lagos West',    'Ifako-Ijaiye',   NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Ikeja',         'Lagos West',    'Ikeja',          NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Mushin',        'Lagos West',    'Mushin I',       NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Ojo',           'Lagos West',    'Ojo',            NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Oshodi-Isolo',  'Lagos West',    'Oshodi-Isolo I', NOW());

-- Lagos Central senatorial district (5 LGAs)
INSERT INTO lga_mapping (id, state, lga, senatorial_district, federal_constituency, created_at) VALUES
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Apapa',         'Lagos Central', 'Apapa',          NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Eti-Osa',       'Lagos Central', 'Eti-Osa',        NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Lagos Island',  'Lagos Central', 'Lagos Island I', NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Lagos Mainland', 'Lagos Central', 'Lagos Mainland', NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Surulere',      'Lagos Central', 'Surulere I',     NOW());

-- Lagos East senatorial district (5 LGAs)
INSERT INTO lga_mapping (id, state, lga, senatorial_district, federal_constituency, created_at) VALUES
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Epe',           'Lagos East',    'Epe',            NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Ibeju-Lekki',   'Lagos East',    'Ibeju-Lekki',    NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Ikorodu',       'Lagos East',    'Ikorodu',        NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Kosofe',        'Lagos East',    'Kosofe',         NOW()),
                                                                                                    (gen_random_uuid(), 'LAGOS', 'Somolu',        'Lagos East',    'Somolu',         NOW());

-- ---- Kano State ----
-- Kano Central, Kano North, Kano South are the three senatorial districts.
-- A representative subset of LGAs:

INSERT INTO lga_mapping (id, state, lga, senatorial_district, federal_constituency, created_at) VALUES
                                                                                                    (gen_random_uuid(), 'KANO', 'Kano Municipal', 'Kano Central', 'Kano Municipal',  NOW()),
                                                                                                    (gen_random_uuid(), 'KANO', 'Fagge',          'Kano Central', 'Fagge',           NOW()),
                                                                                                    (gen_random_uuid(), 'KANO', 'Dala',           'Kano Central', 'Dala',            NOW()),
                                                                                                    (gen_random_uuid(), 'KANO', 'Gwale',          'Kano Central', 'Gwale',           NOW()),
                                                                                                    (gen_random_uuid(), 'KANO', 'Tarauni',        'Kano Central', 'Tarauni',         NOW()),
                                                                                                    (gen_random_uuid(), 'KANO', 'Nassarawa',      'Kano Central', 'Nassarawa',       NOW()),
                                                                                                    (gen_random_uuid(), 'KANO', 'Ungogo',         'Kano Central', 'Ungogo',          NOW()),
                                                                                                    (gen_random_uuid(), 'KANO', 'Kumbotso',       'Kano Central', 'Kumbotso',        NOW()),
                                                                                                    (gen_random_uuid(), 'KANO', 'Dawakin Kudu',   'Kano Central', 'Dawakin Kudu',    NOW()),
                                                                                                    (gen_random_uuid(), 'KANO', 'Madobi',         'Kano Central', 'Madobi',          NOW());