-- Bereinigung nach Zusammenlegung von Weichengleisen (SBf, HBf)
-- ACHTUNG: Gemeinsame DB. Vorher pruefen/sichern. Syntax: PostgreSQL (BOOL_OR).
-- Empfohlen: parcours, stellwerk und fahrzeuge vorher stoppen, keine Fahrstrasse reserviert.
-- Nach dem Lauf Services starten: Fahrstrassen/Gleise werden aus XML bzw. parcours neu aufgebaut.
-- Spaltennamen (bereich, name, laenge, verdeckt, last_change_ms, besetzt) siehe fz_gleis.sql;
-- die Spalten von FZ_FAHRZEUG_POSITION (gleisId -> bereich, name) bitte vorab pruefen.

BEGIN;

-- 1. FZ_GLEIS: neue Gleise anlegen bzw. fehlende Parameter aus den alten Gleisen uebernehmen
--    (laenge = Summe der alten Laengen, verdeckt = ODER der alten Werte)

INSERT INTO fz_gleis (bereich,name,last_change_ms,besetzt,laenge,verdeckt)
SELECT 'SBf','W1+W2',0,false,(SELECT SUM(laenge) FROM fz_gleis WHERE bereich='SBf' AND name IN ('W1','W2')),(SELECT BOOL_OR(verdeckt) FROM fz_gleis WHERE bereich='SBf' AND name IN ('W1','W2'))
WHERE NOT EXISTS (SELECT 1 FROM fz_gleis WHERE bereich='SBf' AND name='W1+W2');

UPDATE fz_gleis SET laenge=(SELECT SUM(laenge) FROM fz_gleis WHERE bereich='SBf' AND name IN ('W1','W2')), verdeckt=(SELECT BOOL_OR(verdeckt) FROM fz_gleis WHERE bereich='SBf' AND name IN ('W1','W2'))
WHERE bereich='SBf' AND name='W1+W2' AND laenge IS NULL;

INSERT INTO fz_gleis (bereich,name,last_change_ms,besetzt,laenge,verdeckt)
SELECT 'SBf','W1006+1007+W1008',0,false,(SELECT SUM(laenge) FROM fz_gleis WHERE bereich='SBf' AND name IN ('W1006','1007','W1008')),(SELECT BOOL_OR(verdeckt) FROM fz_gleis WHERE bereich='SBf' AND name IN ('W1006','1007','W1008'))
WHERE NOT EXISTS (SELECT 1 FROM fz_gleis WHERE bereich='SBf' AND name='W1006+1007+W1008');

UPDATE fz_gleis SET laenge=(SELECT SUM(laenge) FROM fz_gleis WHERE bereich='SBf' AND name IN ('W1006','1007','W1008')), verdeckt=(SELECT BOOL_OR(verdeckt) FROM fz_gleis WHERE bereich='SBf' AND name IN ('W1006','1007','W1008'))
WHERE bereich='SBf' AND name='W1006+1007+W1008' AND laenge IS NULL;

INSERT INTO fz_gleis (bereich,name,last_change_ms,besetzt,laenge,verdeckt)
SELECT 'HBf','W3+W4',0,false,(SELECT SUM(laenge) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W3','W4')),(SELECT BOOL_OR(verdeckt) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W3','W4'))
WHERE NOT EXISTS (SELECT 1 FROM fz_gleis WHERE bereich='HBf' AND name='W3+W4');

UPDATE fz_gleis SET laenge=(SELECT SUM(laenge) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W3','W4')), verdeckt=(SELECT BOOL_OR(verdeckt) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W3','W4'))
WHERE bereich='HBf' AND name='W3+W4' AND laenge IS NULL;

INSERT INTO fz_gleis (bereich,name,last_change_ms,besetzt,laenge,verdeckt)
SELECT 'HBf','W14+W15',0,false,(SELECT SUM(laenge) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W14','W15')),(SELECT BOOL_OR(verdeckt) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W14','W15'))
WHERE NOT EXISTS (SELECT 1 FROM fz_gleis WHERE bereich='HBf' AND name='W14+W15');

UPDATE fz_gleis SET laenge=(SELECT SUM(laenge) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W14','W15')), verdeckt=(SELECT BOOL_OR(verdeckt) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W14','W15'))
WHERE bereich='HBf' AND name='W14+W15' AND laenge IS NULL;

INSERT INTO fz_gleis (bereich,name,last_change_ms,besetzt,laenge,verdeckt)
SELECT 'HBf','W20+W22',0,false,(SELECT SUM(laenge) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W20','W22')),(SELECT BOOL_OR(verdeckt) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W20','W22'))
WHERE NOT EXISTS (SELECT 1 FROM fz_gleis WHERE bereich='HBf' AND name='W20+W22');

UPDATE fz_gleis SET laenge=(SELECT SUM(laenge) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W20','W22')), verdeckt=(SELECT BOOL_OR(verdeckt) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W20','W22'))
WHERE bereich='HBf' AND name='W20+W22' AND laenge IS NULL;

INSERT INTO fz_gleis (bereich,name,last_change_ms,besetzt,laenge,verdeckt)
SELECT 'HBf','W25+W26',0,false,(SELECT SUM(laenge) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W25','W26')),(SELECT BOOL_OR(verdeckt) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W25','W26'))
WHERE NOT EXISTS (SELECT 1 FROM fz_gleis WHERE bereich='HBf' AND name='W25+W26');

UPDATE fz_gleis SET laenge=(SELECT SUM(laenge) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W25','W26')), verdeckt=(SELECT BOOL_OR(verdeckt) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W25','W26'))
WHERE bereich='HBf' AND name='W25+W26' AND laenge IS NULL;

INSERT INTO fz_gleis (bereich,name,last_change_ms,besetzt,laenge,verdeckt)
SELECT 'HBf','W27+W28',0,false,(SELECT SUM(laenge) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W27','W28')),(SELECT BOOL_OR(verdeckt) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W27','W28'))
WHERE NOT EXISTS (SELECT 1 FROM fz_gleis WHERE bereich='HBf' AND name='W27+W28');

UPDATE fz_gleis SET laenge=(SELECT SUM(laenge) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W27','W28')), verdeckt=(SELECT BOOL_OR(verdeckt) FROM fz_gleis WHERE bereich='HBf' AND name IN ('W27','W28'))
WHERE bereich='HBf' AND name='W27+W28' AND laenge IS NULL;

-- 2. Fahrzeugpositionen auf alten Gleisen auf 'unbekannt' setzen (Abstand bezog sich auf das alte Gleis)
UPDATE fz_fahrzeug_position SET bereich=NULL, name=NULL, abstand=0
WHERE (bereich='SBf' AND name IN ('W1','W2')) OR (bereich='SBf' AND name IN ('W1006','1007','W1008')) OR (bereich='HBf' AND name IN ('W3','W4')) OR (bereich='HBf' AND name IN ('W14','W15')) OR (bereich='HBf' AND name IN ('W20','W22')) OR (bereich='HBf' AND name IN ('W25','W26')) OR (bereich='HBf' AND name IN ('W27','W28'));

-- 3. Alte Gleise loeschen (PA_GLEIS, SW_GLEIS, FZ_GLEIS)
DELETE FROM pa_gleis WHERE (bereich='SBf' AND name IN ('W1','W2')) OR (bereich='SBf' AND name IN ('W1006','1007','W1008')) OR (bereich='HBf' AND name IN ('W3','W4')) OR (bereich='HBf' AND name IN ('W14','W15')) OR (bereich='HBf' AND name IN ('W20','W22')) OR (bereich='HBf' AND name IN ('W25','W26')) OR (bereich='HBf' AND name IN ('W27','W28'));
DELETE FROM sw_gleis WHERE (bereich='SBf' AND name IN ('W1','W2')) OR (bereich='SBf' AND name IN ('W1006','1007','W1008')) OR (bereich='HBf' AND name IN ('W3','W4')) OR (bereich='HBf' AND name IN ('W14','W15')) OR (bereich='HBf' AND name IN ('W20','W22')) OR (bereich='HBf' AND name IN ('W25','W26')) OR (bereich='HBf' AND name IN ('W27','W28'));
DELETE FROM fz_gleis WHERE (bereich='SBf' AND name IN ('W1','W2')) OR (bereich='SBf' AND name IN ('W1006','1007','W1008')) OR (bereich='HBf' AND name IN ('W3','W4')) OR (bereich='HBf' AND name IN ('W14','W15')) OR (bereich='HBf' AND name IN ('W20','W22')) OR (bereich='HBf' AND name IN ('W25','W26')) OR (bereich='HBf' AND name IN ('W27','W28'));

-- 4. Fahrstrassen: Namen enthalten Gleisnamen -> alte Eintraege sind Waisen.
--    Wird alles aus XML (parcours) bzw. per loadParcours (fahrzeuge) neu aufgebaut.
DELETE FROM fz_fahrstrasse_elemente;
DELETE FROM fz_fahrstrasse;
DELETE FROM pa_status;
DELETE FROM sw_fahrstrasse_elemente;
DELETE FROM sw_fahrstrasse;

COMMIT;
