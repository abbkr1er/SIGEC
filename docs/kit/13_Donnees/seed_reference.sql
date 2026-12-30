-- Bootstrap de référence uniquement. Base jetable, hors production.
-- Exécuter après V001, avant ouverture du service. Ne pas utiliser comme migration de production.
BEGIN;
DO $$ BEGIN IF current_database() !~ '^sigec_(demo|test)(_[a-z0-9]+)?$' THEN RAISE EXCEPTION 'Base non autorisée'; END IF; END $$;
INSERT INTO ref.country(id,code,name,active) VALUES ('5ddd953b-2978-5e64-9e71-2d2bea3a6630','CM','Cameroun',true) ON CONFLICT (code) DO NOTHING;
INSERT INTO ref.country(id,code,name,active) VALUES ('a530af2d-3274-512f-8669-43f108722197','CF','République centrafricaine',true) ON CONFLICT (code) DO NOTHING;
INSERT INTO ref.country(id,code,name,active) VALUES ('d0825b91-49be-5473-b4b3-6b07ec1c734d','CG','Congo',true) ON CONFLICT (code) DO NOTHING;
INSERT INTO ref.country(id,code,name,active) VALUES ('7d16125b-075e-568c-9a12-3114be49ef7d','GA','Gabon',true) ON CONFLICT (code) DO NOTHING;
INSERT INTO ref.country(id,code,name,active) VALUES ('a6812086-4cc8-5708-9fd0-ff2b5f37f91d','GQ','Guinée équatoriale',true) ON CONFLICT (code) DO NOTHING;
INSERT INTO ref.country(id,code,name,active) VALUES ('2398ee64-2d83-59c4-a411-12160c471d31','TD','Tchad',true) ON CONFLICT (code) DO NOTHING;
INSERT INTO ref.currency(id,code,name,minor_units,active) VALUES ('1a248c96-5b08-5bea-8355-bf5d4fbec9c7','EUR','Euro',2,true) ON CONFLICT (code) DO NOTHING;
INSERT INTO ref.currency(id,code,name,minor_units,active) VALUES ('85d36aca-ac41-5706-b5ec-d2a8656a29fb','USD','Dollar américain',2,true) ON CONFLICT (code) DO NOTHING;
INSERT INTO ref.currency(id,code,name,minor_units,active) VALUES ('2ddd4c68-ffc3-527f-a470-e251ff008be9','XAF','Franc CFA BEAC',0,true) ON CONFLICT (code) DO NOTHING;
INSERT INTO org.institution(id,code,name,kind,status,country_id) SELECT '353dd318-387d-5a1b-afb5-c14fe3de1067','DEMO-CM-01','Banque fictive CM 01','BANK','ACTIVE',id FROM ref.country WHERE code='CM' ON CONFLICT (code) DO NOTHING;
INSERT INTO org.institution(id,code,name,kind,status,country_id) SELECT 'c6ff09bf-a5b7-51ba-929b-27eda4d3fafa','DEMO-CM-02','Banque fictive CM 02','BANK','ACTIVE',id FROM ref.country WHERE code='CM' ON CONFLICT (code) DO NOTHING;
INSERT INTO org.institution(id,code,name,kind,status,country_id) SELECT '0876cb9d-b744-57ae-800a-846c8562184e','DEMO-CF-01','Banque fictive CF 01','BANK','ACTIVE',id FROM ref.country WHERE code='CF' ON CONFLICT (code) DO NOTHING;
INSERT INTO org.institution(id,code,name,kind,status,country_id) SELECT '23e8998d-2abe-5cd1-90bb-33fe395448cd','DEMO-CF-02','Banque fictive CF 02','BANK','ACTIVE',id FROM ref.country WHERE code='CF' ON CONFLICT (code) DO NOTHING;
INSERT INTO org.institution(id,code,name,kind,status,country_id) SELECT 'a52bec94-32ea-5a21-aa23-680628b8f786','DEMO-CG-01','Banque fictive CG 01','BANK','ACTIVE',id FROM ref.country WHERE code='CG' ON CONFLICT (code) DO NOTHING;
INSERT INTO org.institution(id,code,name,kind,status,country_id) SELECT 'ac44ae0a-b9e6-5054-ad3f-a3e494342844','DEMO-CG-02','Banque fictive CG 02','BANK','ACTIVE',id FROM ref.country WHERE code='CG' ON CONFLICT (code) DO NOTHING;
INSERT INTO org.institution(id,code,name,kind,status,country_id) SELECT 'd1a2c480-150b-539e-852b-c32b7d77fdac','DEMO-GA-01','Banque fictive GA 01','BANK','ACTIVE',id FROM ref.country WHERE code='GA' ON CONFLICT (code) DO NOTHING;
INSERT INTO org.institution(id,code,name,kind,status,country_id) SELECT '8832ec8a-a613-529d-b4f0-759899df4cff','DEMO-GA-02','Banque fictive GA 02','BANK','ACTIVE',id FROM ref.country WHERE code='GA' ON CONFLICT (code) DO NOTHING;
INSERT INTO org.institution(id,code,name,kind,status,country_id) SELECT 'bbfa615f-cd4b-517b-8337-d62b375f9aa0','DEMO-GQ-01','Banque fictive GQ 01','BANK','ACTIVE',id FROM ref.country WHERE code='GQ' ON CONFLICT (code) DO NOTHING;
INSERT INTO org.institution(id,code,name,kind,status,country_id) SELECT 'aab67a75-0ec6-53bb-8494-a87076d37690','DEMO-GQ-02','Banque fictive GQ 02','BANK','ACTIVE',id FROM ref.country WHERE code='GQ' ON CONFLICT (code) DO NOTHING;
INSERT INTO org.institution(id,code,name,kind,status,country_id) SELECT 'c69b3236-d0ba-5bda-b642-3d1dabefb26d','DEMO-TD-01','Banque fictive TD 01','BANK','ACTIVE',id FROM ref.country WHERE code='TD' ON CONFLICT (code) DO NOTHING;
INSERT INTO org.institution(id,code,name,kind,status,country_id) SELECT 'e00a9ca5-6c17-59bb-a5e8-a47a56a1c4f3','DEMO-TD-02','Banque fictive TD 02','BANK','ACTIVE',id FROM ref.country WHERE code='TD' ON CONFLICT (code) DO NOTHING;
COMMIT;
