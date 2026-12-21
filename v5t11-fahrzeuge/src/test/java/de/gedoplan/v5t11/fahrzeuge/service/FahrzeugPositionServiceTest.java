package de.gedoplan.v5t11.fahrzeuge.service;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeug;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugPosition;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeugdecoder;
import de.gedoplan.v5t11.fahrzeuge.service.ParcoursService.Nachbar;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;
import de.gedoplan.v5t11.util.domain.attribute.DecoderAdr;
import de.gedoplan.v5t11.util.domain.attribute.SystemTyp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import org.jboss.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FahrzeugPositionServiceTest {

  private FahrzeugPositionService service;
  private Gleis g1;
  private Gleis g2;
  private Gleis g3;
  private FahrzeugPosition position;

  // Nachbarn: (g1, vor) -> g2; (g2, nach) -> g1 [Zählrichtung von g1 vorwärts]; (g1, nach) -> g3 gegenläufig
  private BiFunction<Gleis, Boolean, Optional<Nachbar>> suche;

  @BeforeEach
  void init() {
    this.service = new FahrzeugPositionService();
    this.service.logger = Logger.getLogger(FahrzeugPositionServiceTest.class);

    this.g1 = gleis("G1@B", 1000);
    this.g2 = gleis("G2@B", 500);
    this.g3 = gleis("G3@B", 800);

    this.suche = (g, inZ) -> {
      if (g == this.g1 && inZ) {
        return Optional.of(new Nachbar(this.g2, true));
      }
      if (g == this.g2 && !inZ) {
        return Optional.of(new Nachbar(this.g1, false));
      }
      if (g == this.g1 && !inZ) {
        return Optional.of(new Nachbar(this.g3, false));
      }
      return Optional.empty();
    };

    this.position = new FahrzeugPosition("V1");
    this.position.setGleisId(this.g1.getId());
  }

  private static Gleis gleis(String id, Integer laenge) {
    Gleis gleis = new Gleis(BereichselementId.fromString(id));
    gleis.setLaenge(laenge);
    return gleis;
  }

  @Test
  void innerhalbGleis() {
    this.position.setAbstand(100);
    assertTrue(this.service.berechnePosition(this.position, this.g1, 200, this.suche));
    assertEquals(300, this.position.getAbstand());
    assertEquals(this.g1.getId(), this.position.getGleisId());
  }

  @Test
  void rueckwaertsInnerhalbGleis() {
    this.position.setAbstand(500);
    this.position.setRueckwaerts(true);
    this.service.berechnePosition(this.position, this.g1, 200, this.suche);
    assertEquals(300, this.position.getAbstand());
    assertTrue(this.position.isZaehlrichtung());
  }

  @Test
  void wechselInZaehlrichtung() {
    this.position.setAbstand(900);
    this.service.berechnePosition(this.position, this.g1, 150, this.suche);
    assertEquals(this.g2.getId(), this.position.getGleisId());
    assertEquals(50, this.position.getAbstand());
    assertTrue(this.position.isZaehlrichtung());
  }

  @Test
  void wechselGegenZaehlrichtung() {
    this.position.setAbstand(50);
    this.position.setRueckwaerts(true);
    this.service.berechnePosition(this.position, this.g1, 100, this.suche);
    // Nachbar g3 wird gegen seine Zählrichtung durchfahren: Abstand vom Ende, Fahrtrichtung bleibt relativ zur Zählung gleich
    assertEquals(this.g3.getId(), this.position.getGleisId());
    assertEquals(750, this.position.getAbstand());
    assertTrue(this.position.isZaehlrichtung());
  }

  @Test
  void wechselMitRichtungsumkehrZurZaehlung() {
    // g1 in Zählrichtung verlassen, Nachbar g3 wird aber gegen seine Zählrichtung durchfahren
    BiFunction<Gleis, Boolean, Optional<Nachbar>> s = (g, inZ) -> Optional.of(new Nachbar(this.g3, false));
    this.position.setAbstand(900);
    this.service.berechnePosition(this.position, this.g1, 150, s);
    assertEquals(this.g3.getId(), this.position.getGleisId());
    assertEquals(750, this.position.getAbstand());
    assertFalse(this.position.isZaehlrichtung());
  }

  @Test
  void ueberMehrereGleise() {
    this.position.setAbstand(900);
    this.service.berechnePosition(this.position, this.g1, 100 + 500 + 100, this.suche);
    // g1 -> g2 (500) -> kein Nachbar nach g2: klemmt am Ende von g2
    assertEquals(this.g2.getId(), this.position.getGleisId());
    assertEquals(500, this.position.getAbstand());
  }

  @Test
  void stumpfgleisKlemmt() {
    this.position.setGleisId(this.g2.getId());
    this.position.setAbstand(400);
    this.service.berechnePosition(this.position, this.g2, 300, this.suche);
    assertEquals(500, this.position.getAbstand());
  }

  @Test
  void gleisOhneLaenge() {
    // Unbekannte Länge zählt als 0; ohne Nachbarn klemmt die Position am Gleisende (= 0)
    Gleis g = gleis("G4@B", null);
    this.position.setGleisId(g.getId());
    this.position.setAbstand(100);
    this.service.berechnePosition(this.position, g, 5000, this.suche);
    assertEquals(g.getId(), this.position.getGleisId());
    assertEquals(0, this.position.getAbstand());
  }

  @Test
  void keineAenderung() {
    this.position.setAbstand(100);
    assertFalse(this.service.berechnePosition(this.position, this.g1, 0, this.suche));
  }

  // ---------- Front am Prellbock ----------

  @Test
  void stumpfgleisFrontEinzelfahrzeug() {
    // Fahrzeug 100 mm lang: Front (Mitte + 50) stoppt am Gleisende 500 -> Mitte 450
    this.position.setGleisId(this.g2.getId());
    this.position.setAbstand(400);
    assertTrue(this.service.berechnePosition(this.position, this.g2, 200, 50, this.suche));
    assertEquals(this.g2.getId(), this.position.getGleisId());
    assertEquals(450, this.position.getAbstand());
  }

  @Test
  void stumpfgleisFrontGeschobenerZug() {
    // Zug 100 mm + 2 Wagen à 100 mm, Wagen vorn: Front des letzten Wagens 250 mm vor der Mitte des Zugfahrzeugs
    this.position.setGleisId(this.g2.getId());
    this.position.setAbstand(200);
    this.position.setZaehlrichtung(false);
    this.position.setRueckwaerts(true); // Fahrtrichtung in Zählrichtung
    assertTrue(this.service.berechnePosition(this.position, this.g2, 300, 250, this.suche));
    assertEquals(250, this.position.getAbstand());
    assertFalse(this.position.isZaehlrichtung());
  }

  @Test
  void stumpfgleisFrontBereitsAmEnde() {
    this.position.setGleisId(this.g2.getId());
    this.position.setAbstand(450);
    assertFalse(this.service.berechnePosition(this.position, this.g2, 200, 50, this.suche));
    assertEquals(450, this.position.getAbstand());
  }

  @Test
  void stumpfgleisFrontAufNachbargleis() {
    // Mitte noch auf g1, Front bereits auf g2 (Stumpfgleis): Front stoppt bei 500, Mitte liegt auf g2 bei 350
    this.position.setAbstand(900);
    assertTrue(this.service.berechnePosition(this.position, this.g1, 600, 150, this.suche));
    assertEquals(this.g2.getId(), this.position.getGleisId());
    assertEquals(350, this.position.getAbstand());
  }

  @Test
  void stumpfgleisFrontMitteBleibtAufVorherigemGleis() {
    // Front stoppt am Ende von g2 (500); Mitte liegt wegen Offset 700 noch auf g1 bei 800
    this.position.setAbstand(900);
    assertTrue(this.service.berechnePosition(this.position, this.g1, 600, 700, this.suche));
    assertEquals(this.g1.getId(), this.position.getGleisId());
    assertEquals(800, this.position.getAbstand());
  }

  @Test
  void stumpfgleisWegfahrenVomPrellbock() {
    // Rückwärts weg vom Ende: Front (in Fahrtrichtung vorn) ist die andere Seite, keine Behinderung
    this.position.setGleisId(this.g2.getId());
    this.position.setAbstand(450);
    this.position.setRueckwaerts(true);
    assertTrue(this.service.berechnePosition(this.position, this.g2, 100, 50, this.suche));
    assertEquals(350, this.position.getAbstand());
  }

  @Test
  void frontOffsetEinzelfahrzeug() {
    assertEquals(50, FahrzeugPositionService.frontOffset(fahrzeug("V1", this.g1, 300, true, false, 5)));
  }

  @Test
  void frontOffsetGezogenerZug() {
    Fahrzeug zug = fahrzeug("Z", this.g1, 300, true, false, 5);
    zug.getGezogeneFahrzeuge().add(fahrzeug("W1", this.g1, 0, true, false, 0));
    zug.getGezogeneFahrzeuge().add(fahrzeug("W2", this.g1, 0, true, false, 0));
    // Kette hinten (zugGegenlaeufig=false, vorwärts): Front ist die des Zugfahrzeugs
    assertEquals(50, FahrzeugPositionService.frontOffset(zug));
  }

  @Test
  void frontOffsetGeschobenerZug() {
    Fahrzeug zug = fahrzeug("Z", this.g1, 300, true, true, 5);
    zug.getGezogeneFahrzeuge().add(fahrzeug("W1", this.g1, 0, true, false, 0));
    zug.getGezogeneFahrzeuge().add(fahrzeug("W2", this.g1, 0, true, false, 0));
    // zugGegenlaeufig=false, rückwärts: Kette liegt vorn -> halbe Zuglänge + Summe der Wagenlängen
    assertEquals(250, FahrzeugPositionService.frontOffset(zug));

    // Kette vorn am Zugfahrzeug (zugGegenlaeufig=true) und vorwärts: ebenfalls geschoben
    zug.setZugGegenlaeufig(true);
    zug.getPosition().setRueckwaerts(false);
    assertEquals(250, FahrzeugPositionService.frontOffset(zug));

    // Kette vorn am Zugfahrzeug und rückwärts: gezogen
    zug.getPosition().setRueckwaerts(true);
    assertEquals(50, FahrzeugPositionService.frontOffset(zug));
  }

  // ---------- Verschiebung für gezogene Fahrzeuge ----------

  @Test
  void kettePositionInnerhalbGleis() {
    // Kette gegen Zählrichtung ab Abstand 600
    var ziel = this.service.verschiebePosition("V2", this.g1, 600 - 300, true, false, this.suche);
    assertEquals(this.g1, ziel.gleis());
    assertEquals(300, ziel.abstand());
    assertTrue(ziel.zaehlrichtung());
  }

  @Test
  void ketteUeberGleisende() {
    // Abstand 1200 in Zählrichtung: 200 Überhang auf g2
    var ziel = this.service.verschiebePosition("V2", this.g1, 1200, true, true, this.suche);
    assertEquals(this.g2, ziel.gleis());
    assertEquals(200, ziel.abstand());
    assertTrue(ziel.zaehlrichtung());
  }

  @Test
  void ketteUeberGleisanfangMitRichtungsumkehr() {
    // Abstand -100 gegen Zählrichtung: g3 wird gegen seine Zählrichtung betreten -> 800 - 100
    var ziel = this.service.verschiebePosition("V2", this.g1, -100, true, false, this.suche);
    assertEquals(this.g3, ziel.gleis());
    assertEquals(700, ziel.abstand());
    assertTrue(ziel.zaehlrichtung());
  }

  @Test
  void ketteStumpfgleisKlemmt() {
    var ziel = this.service.verschiebePosition("V2", this.g2, 900, true, true, this.suche);
    assertEquals(this.g2, ziel.gleis());
    assertEquals(500, ziel.abstand());
  }

  @Test
  void ketteGleisOhneLaengeZaehltAlsNull() {
    Gleis ohne = gleis("G9@B", null);
    var ziel = this.service.verschiebePosition("V2", ohne, 100, true, true, this.suche);
    assertEquals(ohne, ziel.gleis());
    assertEquals(0, ziel.abstand());
  }

  @Test
  void ketteZwischengleisOhneLaengeWirdDurchlaufen() {
    Gleis ohne = gleis("G9@B", null);
    BiFunction<Gleis, Boolean, Optional<Nachbar>> suche2 = (g, inZ) -> {
      if (g == this.g1 && inZ) {
        return Optional.of(new Nachbar(ohne, true));
      }
      if (g == ohne && inZ) {
        return Optional.of(new Nachbar(this.g2, true));
      }
      return Optional.empty();
    };
    var ziel = this.service.verschiebePosition("V2", this.g1, 1200, true, true, suche2);
    assertEquals(this.g2, ziel.gleis());
    assertEquals(200, ziel.abstand());
    assertTrue(ziel.zaehlrichtung());
  }

  // ---------- Auslöser von Besetztmeldungen ----------

  private Fahrzeug fahrzeug(String nr, Gleis gleis, int abstand, boolean zaehlrichtung, boolean rueckwaerts, int fahrstufe) {
    Fahrzeug f = new Fahrzeug(nr);
    f.setLaenge(100);
    Fahrzeugdecoder decoder = new Fahrzeugdecoder(null, new DecoderAdr(SystemTyp.DCC, 3), new ArrayList<>(), new ArrayList<>());
    decoder.setAktiv(true);
    f.setFahrzeugdecoder(decoder);
    FahrzeugPosition p = f.getPosition();
    p.setGleisId(gleis.getId());
    p.setAbstand(abstand);
    p.setZaehlrichtung(zaehlrichtung);
    p.setRueckwaerts(rueckwaerts);
    p.setFahrstufe(fahrstufe);
    return f;
  }

  private List<FahrzeugPositionService.Kandidat> ausloeser(Gleis g, Fahrzeug... fahrzeuge) {
    return this.service.findeAusloeser(g, List.of(fahrzeuge), this.suche,
        id -> Optional.of(Map.of(this.g1.getId(), this.g1, this.g2.getId(), this.g2, this.g3.getId(), this.g3).get(id)));
  }

  private static FahrzeugPositionService.Kandidat kandidat(String nr, long kd) {
    return new FahrzeugPositionService.Kandidat(new Fahrzeug(nr), null, kd, kd);
  }

  @Test
  void korrekturKandidatKeiner() {
    assertTrue(FahrzeugPositionService.waehleKorrekturKandidat(List.of(), 500, 50).isEmpty());
  }

  @Test
  void korrekturKandidatZuWeit() {
    assertTrue(FahrzeugPositionService.waehleKorrekturKandidat(List.of(kandidat("A", 501), kandidat("B", -800)), 500, 50).isEmpty());
  }

  @Test
  void korrekturKandidatEinzigerNaher() {
    var k = FahrzeugPositionService.waehleKorrekturKandidat(List.of(kandidat("A", -500), kandidat("B", 800)), 500, 50);
    assertEquals("A", k.get().fahrzeug().getBetriebsnummer());
  }

  @Test
  void korrekturKandidatMehrdeutig() {
    assertTrue(FahrzeugPositionService.waehleKorrekturKandidat(List.of(kandidat("A", 100), kandidat("B", -149)), 500, 50).isEmpty());
  }

  @Test
  void korrekturKandidatEindeutigNachAbsolutwert() {
    var k = FahrzeugPositionService.waehleKorrekturKandidat(List.of(kandidat("A", 300), kandidat("B", -100), kandidat("C", 160)), 500, 50);
    assertEquals("B", k.get().fahrzeug().getBetriebsnummer());
  }

  @Test
  void korrekturVorwaertsInnerhalbGleis() {
    this.position.setAbstand(400);
    assertTrue(this.service.korrigiere(this.position, 100, this.suche, id -> Optional.of(this.g1)));
    assertEquals(500, this.position.getAbstand());
  }

  @Test
  void korrekturRueckwaertsInnerhalbGleis() {
    this.position.setAbstand(400);
    assertTrue(this.service.korrigiere(this.position, -100, this.suche, id -> Optional.of(this.g1)));
    assertEquals(300, this.position.getAbstand());
  }

  @Test
  void korrekturBeiRueckwaertsfahrtGegenZaehlrichtung() {
    // Fahrtrichtung gegen die Zählrichtung: Korrektur nach vorn verkleinert den Abstand
    this.position.setAbstand(400);
    this.position.setRueckwaerts(true);
    assertTrue(this.service.korrigiere(this.position, 100, this.suche, id -> Optional.of(this.g1)));
    assertEquals(300, this.position.getAbstand());
  }

  @Test
  void korrekturUeberGleisgrenze() {
    this.position.setAbstand(950);
    assertTrue(this.service.korrigiere(this.position, 100, this.suche, id -> Optional.of(this.g1)));
    assertEquals(this.g2.getId(), this.position.getGleisId());
    assertEquals(50, this.position.getAbstand());
  }

  @Test
  void ausloeserFahrzeugOhneDecoder() {
    Fahrzeug ohneDecoder = fahrzeug("V9", this.g1, 300, true, false, 5);
    ohneDecoder.setFahrzeugdecoder(new Fahrzeugdecoder(null, new DecoderAdr(SystemTyp.NONE, 0), new ArrayList<>(), new ArrayList<>()));
    assertTrue(ausloeser(this.g1, ohneDecoder).isEmpty());
  }

  @Test
  void ausloeserAufGleisInZaehlrichtung() {
    var k = ausloeser(this.g1, fahrzeug("V1", this.g1, 300, true, false, 5));
    assertEquals(1, k.size());
    assertEquals(-350, k.get(0).kd());
  }

  @Test
  void ausloeserAufGleisGegenZaehlrichtung() {
    var k = ausloeser(this.g1, fahrzeug("V1", this.g1, 300, true, true, 5));
    assertEquals(1, k.size());
    assertEquals(750, k.get(0).kd());
  }

  @Test
  void ausloeserAufGleisVor() {
    // g3 wird gegenläufig an g1 angeschlossen: Annäherung an g1 in Zählrichtung von g3
    var k = ausloeser(this.g1, fahrzeug("V1", this.g3, 700, true, false, 5));
    assertEquals(1, k.size());
    assertEquals(50, k.get(0).kd());
  }

  @Test
  void ausloeserAufGleisNach() {
    // g2 -> Annäherung an g1 gegen Zählrichtung
    var k = ausloeser(this.g1, fahrzeug("V1", this.g2, 200, true, true, 5));
    assertEquals(1, k.size());
    assertEquals(-150, k.get(0).kd());
  }

  @Test
  void keinAusloeserWennFahrzeugWegFaehrt() {
    assertTrue(ausloeser(this.g1, fahrzeug("V1", this.g2, 200, true, false, 5)).isEmpty());
  }

  @Test
  void keinAusloeserBeiStillstand() {
    assertTrue(ausloeser(this.g1, fahrzeug("V1", this.g1, 300, true, false, 0)).isEmpty());
  }

  @Test
  void ausloeserBeiGeschobenemZugIstLetzterWagen() {
    Fahrzeug zug = fahrzeug("Z", this.g1, 600, true, true, 5);
    Fahrzeug wagen = fahrzeug("W", this.g1, 300, true, false, 0);
    zug.getGezogeneFahrzeuge().add(wagen);
    var k = ausloeser(this.g1, zug);
    assertEquals(1, k.size());
    assertEquals(wagen, k.get(0).fahrzeug());
    assertEquals(zug, k.get(0).zugFahrzeug());
    assertEquals(750, k.get(0).kd());
  }

  @Test
  void ausloeserBeiGezogenemZugIstZugfahrzeug() {
    Fahrzeug zug = fahrzeug("Z", this.g1, 600, true, false, 5);
    zug.getGezogeneFahrzeuge().add(fahrzeug("W", this.g1, 300, true, false, 0));
    var k = ausloeser(this.g1, zug);
    assertEquals(1, k.size());
    assertEquals(zug, k.get(0).fahrzeug());
    assertEquals(null, k.get(0).zugFahrzeug());
    assertEquals(-650, k.get(0).kd());
  }

  // Lineares Profil: 1000 µm/s je Fahrstufe (Betrag)
  private static final java.util.function.IntToLongFunction LINEAR = fs -> Math.abs(fs) * 1000L;

  private static final double INF = Double.POSITIVE_INFINITY;

  @Test
  void rampeOhneAbvIstKonstantfahrt() {
    // 10 Stufen * 1000 µm/s * 2 s = 20000 µm = 20 mm
    var b = FahrzeugPositionService.rampe(2000, 10, 10, INF, INF, LINEAR);
    assertEquals(20, b.streckeMm());
    assertEquals(10, b.istFahrstufe());
  }

  @Test
  void rampeOhneAbvSpringtSofortAufSoll() {
    var b = FahrzeugPositionService.rampe(2000, 0, 10, INF, INF, LINEAR);
    assertEquals(20, b.streckeMm());
    assertEquals(10, b.istFahrstufe());
  }

  @Test
  void rampeAnfahrenLiefertHalbeStreckeBeiLinearemProfil() {
    // Rate 10 Stufen/s: nach 1 s bei 10 Stufen; Strecke = 0,5 * 10000 µm/s * 1 s = 5 mm
    var b = FahrzeugPositionService.rampe(1000, 0, 10, 10, 10, LINEAR);
    assertEquals(5, b.streckeMm());
    assertEquals(10, b.istFahrstufe(), 1e-9);
  }

  @Test
  void rampeAnfahrenMitKonstantfahrtAmEnde() {
    // 1 s Rampe (5 mm) + 1 s mit 10000 µm/s (10 mm)
    var b = FahrzeugPositionService.rampe(2000, 0, 10, 10, 10, LINEAR);
    assertEquals(15, b.streckeMm());
    assertEquals(10, b.istFahrstufe(), 1e-9);
  }

  @Test
  void rampeTeilweiseDurchlaufen() {
    // Nach 0,5 s: Fahrstufe 5, Strecke = 0,5 * 5000 µm/s * 0,5 s = 1,25 mm -> 1
    var b = FahrzeugPositionService.rampe(500, 0, 10, 10, 10, LINEAR);
    assertEquals(1, b.streckeMm());
    assertEquals(5, b.istFahrstufe(), 1e-9);
  }

  @Test
  void rampeBremsenBisStillstandLiefertBremsweg() {
    // Rate 10 Stufen/s: von 10 auf 0 in 1 s, Strecke 5 mm; danach Stillstand
    var b = FahrzeugPositionService.rampe(3000, 10, 0, 10, 10, LINEAR);
    assertEquals(5, b.streckeMm());
    assertEquals(0, b.istFahrstufe(), 1e-9);
  }

  @Test
  void rampeBremstUndBeschleunigtUnterschiedlich() {
    // Beschleunigen langsam (5 Stufen/s), Bremsen schnell (20 Stufen/s)
    var an = FahrzeugPositionService.rampe(2000, 0, 10, 5, 20, LINEAR); // 2 s Rampe: 0,5*10000*2 = 10 mm
    assertEquals(10, an.streckeMm());
    var ab = FahrzeugPositionService.rampe(2000, 10, 0, 5, 20, LINEAR); // 0,5 s Rampe: 0,5*10000*0,5 = 2,5 mm
    assertEquals(2, ab.streckeMm());
  }

  @Test
  void rampeRichtungswechselBremstErstAufNull() {
    // Von +10 auf -10, Rate 10: 1 s bremsen (+5 mm), 1 s beschleunigen rückwärts (-5 mm)
    var b = FahrzeugPositionService.rampe(2000, 10, -10, 10, 10, LINEAR);
    assertEquals(0, b.streckeMm());
    assertEquals(-10, b.istFahrstufe(), 1e-9);

    // Nach 1,5 s: +5 mm, dann -1,25 mm -> netto 3,75 mm -> 3
    var b2 = FahrzeugPositionService.rampe(1500, 10, -10, 10, 10, LINEAR);
    assertEquals(3, b2.streckeMm());
    assertEquals(-5, b2.istFahrstufe(), 1e-9);
  }

  @Test
  void rampeRueckwaertsHatNegativeStrecke() {
    var b = FahrzeugPositionService.rampe(1000, 0, -10, 10, 10, LINEAR);
    assertEquals(-5, b.streckeMm());
    assertEquals(-10, b.istFahrstufe(), 1e-9);
  }

  @Test
  void rampeNutztProfilZwischenStufen() {
    // Nichtlineares Profil: Stufe 0 -> 0, ab Stufe 1 -> 10000 µm/s
    var b = FahrzeugPositionService.rampe(1000, 0, 1, 1, 1, fs -> Math.abs(fs) >= 1 ? 10_000L : 0L);
    // Ramp von 0 nach 1 in 1 s, Geschwindigkeit linear 0 -> 10000: 5 mm
    assertEquals(5, b.streckeMm());
  }

  @Test
  void rampenDauer() {
    assertEquals(1000, FahrzeugPositionService.rampenDauerMillis(0, 10, 10, 10));
    assertEquals(2000, FahrzeugPositionService.rampenDauerMillis(10, -10, 10, 10));
    assertEquals(0, FahrzeugPositionService.rampenDauerMillis(10, 10, 10, 10));
    assertEquals(0, FahrzeugPositionService.rampenDauerMillis(10, 0, INF, INF));
  }

  @Test
  void deltaOhneMotorStartVerzoegerung() {
    assertEquals(500, FahrzeugPositionService.deltaMillis(1000, 0, 0, 1500));
  }

  @Test
  void deltaWaehrendMotorStartVerzoegerungNichtPositiv() {
    // Fahrstufe bei 1000 erhöht, Anlauf bis 3000, Zeitpunkt 2000: noch keine Bewegung
    assertTrue(FahrzeugPositionService.deltaMillis(1000, 0, 3000, 2000) <= 0);
  }

  @Test
  void deltaZaehltNurAbEndeDerMotorStartVerzoegerung() {
    assertEquals(500, FahrzeugPositionService.deltaMillis(1000, 0, 3000, 3500));
  }

  @Test
  void deltaBeruecksichtigtFahrbetriebSeit() {
    assertEquals(200, FahrzeugPositionService.deltaMillis(1000, 2000, 0, 2200));
  }

  @Test
  void deltaMitAltemAnlaufendeIgnoriertAnlauf() {
    // Anlauf lange vorbei, letzte Änderung danach
    assertEquals(1000, FahrzeugPositionService.deltaMillis(5000, 0, 3000, 6000));
  }
}
