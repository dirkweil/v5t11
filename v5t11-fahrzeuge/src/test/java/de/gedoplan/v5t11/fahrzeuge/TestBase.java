package de.gedoplan.v5t11.fahrzeuge;

import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeug;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugFunktion;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugTyp;
import de.gedoplan.v5t11.fahrzeuge.persistence.FahrzeugRepository;
import de.gedoplan.v5t11.util.domain.attribute.SystemTyp;

import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.junit.jupiter.api.BeforeEach;

import static de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugFunktion.FahrzeugFunktionsGruppe.AF;
import static de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugFunktion.FahrzeugFunktionsGruppe.BA;
import static de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugFunktion.FahrzeugFunktionsGruppe.BG;
import static de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugFunktion.FahrzeugFunktionsGruppe.FG;
import static de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugFunktion.FahrzeugFunktionsGruppe.FL;

public class TestBase {

  @Inject
  FahrzeugRepository fahrzeugRepository;

  static boolean dbFilled = false;

  @BeforeEach
  @Transactional 
  void fillDb() {
    if (!dbFilled) {
      if (this.fahrzeugRepository.countAll() != fahrzeuge.length) {
        for (Fahrzeug f : fahrzeuge) {
          if (this.fahrzeugRepository.findById(f.getId()).isEmpty()) {
            this.fahrzeugRepository.persist(f);
          }
        }
      }
      dbFilled = true;
    }
  }

  public static final Fahrzeug lok103_003 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("103 003")
    .systemTyp(SystemTyp.DCC)
    .adresse(1103)
    .funktion(new FahrzeugFunktion(AF, 1, false, false, false, "Maschinenraumbeleuchtung"))
    .funktion(new FahrzeugFunktion(FG, 2, false, false, false, "Motor"))
    .funktion(new FahrzeugFunktion(BG, 3, true, true, false, "Pfeife"))
    .funktion(new FahrzeugFunktion(AF, 4, false, false, false, "Direktsteuerung"))
    .funktion(new FahrzeugFunktion(AF, 5, false, false, false, "Führerstandsbeleuchtung"))
    .funktion(new FahrzeugFunktion(BA, 7, true, false, false, "Schaffnerpfiff"))
    .funktion(new FahrzeugFunktion(BG, 9, false, false, false, "Bremsenquietschen aus"))
    .funktion(new FahrzeugFunktion(BA, 10, true, false, false, "Bitte einsteigen ..."))
    .funktion(new FahrzeugFunktion(BG, 11, false, false, false, "Lüfter"))
    .funktion(new FahrzeugFunktion(BG, 12, true, false, false, "Sanden"))
    .funktion(new FahrzeugFunktion(BA, 13, true, false, false, "... an Gleis 1 fährt ein Zug durch ..."))
    .funktion(new FahrzeugFunktion(BA, 14, true, false, false, "Betriebsgefahr ..."))
    .funktion(new FahrzeugFunktion(BG, 15, false, false, false, "Lüfter2"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_0000_0000, false, false, false, "beidseitig"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_0010_0000, false, false, false, "nur Seite 1"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_1000_0000, false, false, false, "nur Seite 2"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_1010_0000, false, false, false, "Doppel-A"))
    .build();

  public static final Fahrzeug lok110_389 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("110 389")
    .systemTyp(SystemTyp.DCC)
    .adresse(1110)
    .funktion(new FahrzeugFunktion(BG, 1, true, false, false, "Pfeife lang"))
    .funktion(new FahrzeugFunktion(FG, 2, false, false, false, "Motor"))
    .funktion(new FahrzeugFunktion(BG, 3, true, true, false, "Pfeife kurz"))
    .funktion(new FahrzeugFunktion(AF, 4, false, false, false, "Direktsteuerung"))
    .funktion(new FahrzeugFunktion(BG, 5, false, false, false, "Bremsenquietschen aus"))
    .funktion(new FahrzeugFunktion(BA, 7, true, false, false, "Schaffnerpfiff"))
    .funktion(new FahrzeugFunktion(BA, 9, true, false, false, "Türen schließen"))
    .funktion(new FahrzeugFunktion(BA, 10, true, false, false, "???"))
    .funktion(new FahrzeugFunktion(BG, 11, false, false, false, "Kompressor"))
    .funktion(new FahrzeugFunktion(BG, 12, true, false, false, "Sanden"))
    .funktion(new FahrzeugFunktion(BG, 13, true, false, false, "Kabinenfunk"))
    .funktion(new FahrzeugFunktion(BG, 14, true, false, false, "Lüfter"))
    .funktion(new FahrzeugFunktion(BG, 15, false, false, false, "Türenschließen"))
    .funktion(new FahrzeugFunktion(AF, 16, false, false, true, "Geräusche ausblenden"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_0000_0000, false, false, false, "beidseitig"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_0010_0000, false, false, false, "nur Seite 1"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_1000_0000, false, false, false, "nur Seite 2"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_1010_0000, false, false, false, "Doppel-A"))
    .build();

  public static final Fahrzeug lok112_491 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("112 491")
    .systemTyp(SystemTyp.DCC)
    .adresse(1112)
    .funktion(new FahrzeugFunktion(FG, 1, false, false, false, "Motor"))
    .funktion(new FahrzeugFunktion(BG, 2, true, false, false, "Pfeife lang"))
    .funktion(new FahrzeugFunktion(BA, 3, true, false, false, "Schaffnerpfiff"))
    .funktion(new FahrzeugFunktion(BG, 4, true, false, false, "Kompressor"))
    .funktion(new FahrzeugFunktion(BG, 5, true, false, false, "Ankuppeln"))
    .funktion(new FahrzeugFunktion(AF, 6, false, false, false, "Direktsteuerung"))
    .funktion(new FahrzeugFunktion(BA, 7, true, false, false, "???"))
    .funktion(new FahrzeugFunktion(BG, 8, true, false, false, "Sanden"))
    .funktion(new FahrzeugFunktion(AF, 9, false, false, false, "Rangiergang"))
    .funktion(new FahrzeugFunktion(AF, 10, false, false, true, "Geräusche ausblenden"))
    .funktion(new FahrzeugFunktion(BG, 13, true, true, false, "Pfeife kurz"))
    .funktion(new FahrzeugFunktion(BG, 14, true, false, false, "Kurvenquietschen"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_1100_0000_0000, 0b0000_0000_0000_0000, false, false, false, "beidseitig"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_1100_0000_0000, 0b0000_0100_0000_0000, false, false, false, "nur Seite 1"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_1100_0000_0000, 0b0000_1000_0000_0000, false, false, false, "nur Seite 2"))
    .build();

  public static final Fahrzeug lok151_032 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("151 032")
    .decoderName("DHL100")
    .systemTyp(SystemTyp.SX1)
    .adresse(20)
    .build();

  public static final Fahrzeug lok194_183 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("194 183")
    .decoderName("Zimo")
    .systemTyp(SystemTyp.DCC)
    .adresse(1194)
    .funktion(new FahrzeugFunktion(FG, 1, false, false, false, "Motor"))
    .funktion(new FahrzeugFunktion(BG, 2, true, true, false, "Pfeife kurz"))
    .funktion(new FahrzeugFunktion(BG, 3, true, false, false, "Pfeife lang"))
    .funktion(new FahrzeugFunktion(BA, 4, true, false, false, "Schaffnerpfiff"))
    .funktion(new FahrzeugFunktion(BG, 5, true, false, false, "Ankuppeln"))
    .funktion(new FahrzeugFunktion(AF, 6, false, false, false, "Direktsteuerung"))
    .funktion(new FahrzeugFunktion(BG, 7, false, false, false, "Kurvenquietschen"))
    .funktion(new FahrzeugFunktion(BG, 8, false, false, false, "Handpumpe"))
    .funktion(new FahrzeugFunktion(AF, 9, false, false, false, "Rangiergang"))
    .funktion(new FahrzeugFunktion(BG, 10, false, false, false, "Lüfter"))
    .funktion(new FahrzeugFunktion(BG, 11, false, false, false, "Kompressor"))
    .funktion(new FahrzeugFunktion(BG, 12, false, false, false, "Tür"))
    .funktion(new FahrzeugFunktion(AF, 14, false, false, true, "Geräusche ausblenden"))
    .funktion(new FahrzeugFunktion(BG, 15, true, false, false, "Sanden"))
    .build();

  public static final Fahrzeug lok217_001 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("217 001")
    .systemTyp(SystemTyp.SX2)
    .adresse(1217)
    .funktion(new FahrzeugFunktion(AF, 1, false, false, false, "Führerstandsbeleuchtung"))
    .funktion(new FahrzeugFunktion(FG, 2, false, false, false, "Motor"))
    .funktion(new FahrzeugFunktion(BG, 3, true, true, false, "Signalhorn hoch"))
    .funktion(new FahrzeugFunktion(AF, 4, false, false, false, "Direktsteuerung"))
    .funktion(new FahrzeugFunktion(BG, 5, false, false, false, "Bremsenquietschen aus"))
    .funktion(new FahrzeugFunktion(BG, 7, true, false, false, "Signalhorn tief"))
    .funktion(new FahrzeugFunktion(BG, 9, true, false, false, "Hilfsdiesel"))
    .funktion(new FahrzeugFunktion(BG, 10, true, false, false, "Kompressor"))
    .funktion(new FahrzeugFunktion(BA, 11, true, false, false, "Schaffnerpfiff"))
    .funktion(new FahrzeugFunktion(BA, 12, true, false, false, "... an Gleis 1 fährt ein Zug durch ..."))
    .funktion(new FahrzeugFunktion(BG, 13, true, false, false, "Sanden"))
    .funktion(new FahrzeugFunktion(BA, 14, true, false, false, "Bitte einsteigen ..."))
    .funktion(new FahrzeugFunktion(BG, 15, false, false, true, "Geräusche ausblenden"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_0000_0000, false, false, false, "beidseitig"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_0010_0000, false, false, false, "nur Seite 1"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_1000_0000, false, false, false, "nur Seite 2"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_1010_0000, false, false, false, "Doppel-A"))
    .build();

  public static final Fahrzeug lok217_014 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("217 014")
    .decoderName("DH14B+Sound")
    .systemTyp(SystemTyp.SX2)
    .adresse(2217)
    .funktion(new FahrzeugFunktion(AF, 1, false, false, false, "Führerstandsbeleuchtung"))
    .funktion(new FahrzeugFunktion(FG, 2, false, false, false, "Motor"))
    .funktion(new FahrzeugFunktion(BG, 3, true, true, false, "Signalhorn hoch"))
    .funktion(new FahrzeugFunktion(AF, 4, false, false, false, "Direktsteuerung"))
    .funktion(new FahrzeugFunktion(BG, 5, false, false, false, "Bremsenquietschen aus"))
    .funktion(new FahrzeugFunktion(BG, 7, true, false, false, "Signalhorn tief"))
    .funktion(new FahrzeugFunktion(BG, 9, true, false, false, "Hilfsdiesel"))
    .funktion(new FahrzeugFunktion(BG, 10, true, false, false, "Kompressor"))
    .funktion(new FahrzeugFunktion(BA, 11, true, false, false, "Schaffnerpfiff"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_0000_0000, false, false, false, "beidseitig"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_0010_0000, false, false, false, "nur Seite 1"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_1000_0000, false, false, false, "nur Seite 2"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_1010_0000, false, false, false, "Doppel-A"))
    .build();

  public static final Fahrzeug lok230_001 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("230 001")
    .systemTyp(SystemTyp.DCC)
    .adresse(1230)
    .funktion(new FahrzeugFunktion(BG, 1, true, true, false, "Horn kurz"))
    .funktion(new FahrzeugFunktion(FG, 2, false, false, false, "Motor"))
    .funktion(new FahrzeugFunktion(BG, 3, true, false, false, "Horn lang"))
    .funktion(new FahrzeugFunktion(AF, 4, false, false, false, "Direktsteuerung"))
    .funktion(new FahrzeugFunktion(BG, 5, true, false, false, "Druckluft ablassen"))
    .funktion(new FahrzeugFunktion(BG, 7, false, false, false, "Bremsenquietschen aus"))
    .funktion(new FahrzeugFunktion(BG, 9, true, false, false, "Sanden"))
    .funktion(new FahrzeugFunktion(BA, 10, true, false, false, "Schaffnerpfiff"))
    .funktion(new FahrzeugFunktion(BA, 11, true, false, false, "???"))
    .funktion(new FahrzeugFunktion(BG, 12, true, false, false, "Türen schließen"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_0000_0000, false, false, false, "beidseitig"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_0010_0000, false, false, false, "nur Seite 2"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_1000_0000, false, false, false, "nur Seite 1"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_1010_0000, false, false, false, "Doppel-A"))
    .build();

  public static final Fahrzeug lok332_262 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("332 262")
    .decoderName("DHL100")
    .systemTyp(SystemTyp.SX1)
    .adresse(14)
    .build();

  public static final Fahrzeug lok430_119 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("430 119")
    .decoderName("DHL100")
    .systemTyp(SystemTyp.SX1)
    .adresse(16)
    .build();

  public static final Fahrzeug lokE10_472 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("E10 472")
    .systemTyp(SystemTyp.DCC)
    .adresse(1104)
    .funktion(new FahrzeugFunktion(FG, 1, false, false, false, "Motor"))
    .funktion(new FahrzeugFunktion(BG, 2, true, false, false, "Pfeife lang"))
    .funktion(new FahrzeugFunktion(BA, 3, true, false, false, "Schaffnerpfiff"))
    .funktion(new FahrzeugFunktion(BG, 4, true, false, false, "Kompressor"))
    .funktion(new FahrzeugFunktion(BG, 5, true, false, false, "Ankuppeln"))
    .funktion(new FahrzeugFunktion(AF, 6, false, false, false, "Direktsteuerung"))
    .funktion(new FahrzeugFunktion(BA, 7, true, false, false, "???"))
    .funktion(new FahrzeugFunktion(BG, 8, true, false, false, "Sanden"))
    .funktion(new FahrzeugFunktion(AF, 9, false, false, false, "Rangiergang"))
    .funktion(new FahrzeugFunktion(AF, 10, false, false, true, "Geräusche ausblenden"))
    .funktion(new FahrzeugFunktion(BG, 13, true, true, false, "Pfeife kurz"))
    .funktion(new FahrzeugFunktion(BG, 14, true, false, false, "Kurvenquietschen"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_1100_0000_0000, 0b0000_0000_0000_0000, false, false, false, "beidseitig"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_1100_0000_0000, 0b0000_0100_0000_0000, false, false, false, "nur Seite 1"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_1100_0000_0000, 0b0000_1000_0000_0000, false, false, false, "nur Seite 2"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_1100_0000_0000, 0b0000_1100_0000_0000, false, false, false, "Doppel-A"))
    .build();

  public static final Fahrzeug lokE50_047 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("E50 047")
    .systemTyp(SystemTyp.SX2)
    .adresse(1050)
    .funktion(new FahrzeugFunktion(AF, 1, false, false, false, "Führerstandsbeleuchtung"))
    .funktion(new FahrzeugFunktion(FG, 2, false, false, false, "Motor"))
    .funktion(new FahrzeugFunktion(BG, 3, true, false, false, "Pfeife lang"))
    .funktion(new FahrzeugFunktion(AF, 4, false, false, false, "Direktsteuerung"))
    .funktion(new FahrzeugFunktion(BG, 5, true, true, false, "Pfeife kurz"))
    .funktion(new FahrzeugFunktion(BA, 7, true, false, false, "Schaffnerpfiff"))
    .funktion(new FahrzeugFunktion(BG, 9, false, false, false, "Bremsenquietschen aus"))
    .funktion(new FahrzeugFunktion(BG, 10, true, false, false, "Ankuppeln"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_0000_0000, false, false, false, "beidseitig"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_0010_0000, false, false, false, "nur Seite 1"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_1000_0000, false, false, false, "nur Seite 2"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_1010_0000, false, false, false, "Doppel-A"))
    .build();

  public static final Fahrzeug lokE9103 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("E9103")
    .decoderName("DHL100")
    .systemTyp(SystemTyp.SX1)
    .adresse(28)
    .build();

  public static final Fahrzeug lokV100_1365 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("V100 1365")
    .systemTyp(SystemTyp.SX2)
    .adresse(1365)
    .funktion(new FahrzeugFunktion(FG, 2, false, false, false, "Motor"))
    .funktion(new FahrzeugFunktion(BG, 3, true, true, false, "Signalhorn hoch"))
    .funktion(new FahrzeugFunktion(AF, 4, false, false, false, "Direktsteuerung"))
    .funktion(new FahrzeugFunktion(BG, 5, false, false, false, "Bremsenquietschen aus"))
    .funktion(new FahrzeugFunktion(AF, 7, false, false, false, "Führerstandsbeleuchtung"))
    .funktion(new FahrzeugFunktion(BG, 9, true, false, false, "Glocke"))
    .funktion(new FahrzeugFunktion(BG, 10, true, false, false, "Signalhorn tief"))
    .funktion(new FahrzeugFunktion(BG, 11, false, false, false, "Kompressor"))
    .funktion(new FahrzeugFunktion(BA, 12, true, false, false, "Stuttgart Hauptbahnhof, bitte alle aussteigen"))
    .funktion(new FahrzeugFunktion(BA, 13, true, false, false, "Schaffnerpfiff"))
    .funktion(new FahrzeugFunktion(BA, 14, true, false, false, "Türenschließen"))
    .funktion(new FahrzeugFunktion(AF, 15, false, false, true, "Geräusche ausblenden"))
    .funktion(new FahrzeugFunktion(BA, 16, true, false, false, "Bitte einsteigen ..."))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_0000_0000, false, false, false, "beidseitig"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_0010_0000, false, false, false, "nur Seite 1"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_1000_0000, false, false, false, "nur Seite 2"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_1010_0000, 0b0000_0000_1010_0000, false, false, false, "Doppel-A"))
    .build();

  public static final Fahrzeug lokV200_116 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("V200 116")
    .systemTyp(SystemTyp.DCC)
    .adresse(1200)
    .funktion(new FahrzeugFunktion(FG, 1, false, false, false, "Motor"))
    .funktion(new FahrzeugFunktion(BG, 2, true, true, false, "Signalhorn"))
    .funktion(new FahrzeugFunktion(FG, 3, false, false, false, "Motor 2"))
    .funktion(new FahrzeugFunktion(BG, 6, true, false, false, "Abschlammen"))
    .funktion(new FahrzeugFunktion(AF, 7, false, false, false, "Rangiergang"))
    .funktion(new FahrzeugFunktion(BG, 8, false, false, false, "Handbremse"))
    .funktion(new FahrzeugFunktion(BG, 9, false, false, false, "Kompressor"))
    .funktion(new FahrzeugFunktion(BG, 10, false, false, false, "Führerstandstür"))
    .funktion(new FahrzeugFunktion(BG, 11, false, false, false, "Maschinenraumtür"))
    .funktion(new FahrzeugFunktion(BG, 12, false, false, false, "Führerstandsfenster"))
    .funktion(new FahrzeugFunktion(BG, 13, false, false, false, "Seitenfenster"))
    .funktion(new FahrzeugFunktion(BG, 14, false, false, false, "Kraftstoffpumpe"))
    .funktion(new FahrzeugFunktion(BG, 15, false, false, false, "Speisepumpe"))
    .funktion(new FahrzeugFunktion(BG, 16, true, false, false, "Vorwärmgerät"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_0001_1000, 0b0000_0000_0000_0000, false, false, false, "beidseitig"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_0001_1000, 0b0000_0000_0000_1000, false, false, false, "nur weiß"))
    .funktion(new FahrzeugFunktion(FL, 0b0000_0000_0001_1000, 0b0000_0000_0001_0000, false, false, false, "nur rot"))
    .build();

  public static final Fahrzeug lok612_509 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("612 509")
    .systemTyp(SystemTyp.DCC)
    .adresse(1612)
    .funktion(new FahrzeugFunktion(FG, 1, false, false, false, "Motor"))
    .funktion(new FahrzeugFunktion(AF, 2, false, false, false, "Innenbeleuchtung"))
    .funktion(new FahrzeugFunktion(BG, 3, true, true, false, "Signalhorn hoch"))
    .funktion(new FahrzeugFunktion(BG, 4, false, false, false, "Kompressor"))
    .funktion(new FahrzeugFunktion(BA, 5, true, false, false, "Schaffnerpfiff"))
    .funktion(new FahrzeugFunktion(BA, 7, true, false, false, "Bitte einsteigen ..., Türenschließen, Pfiff"))
    .funktion(new FahrzeugFunktion(BA, 8, true, false, false, "Bitte einsteigen ..."))
    .funktion(new FahrzeugFunktion(AF, 10, false, false, true, "Geräusche ausblenden"))
    .funktion(new FahrzeugFunktion(BG, 15, true, false, false, "Signalhorn tief kurz"))
    .funktion(new FahrzeugFunktion(BG, 16, true, false, false, "Signalhorn tief lang"))
    .build();

  public static final Fahrzeug lokVT_11_5019 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("VT 11.5019")
    .decoderName("DHL100")
    .systemTyp(SystemTyp.SX1)
    .adresse(1)
    .build();

  public static final Fahrzeug lokVT_98_9667 = Fahrzeug.builder()
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .betriebsnummer("VT 98 9667")
    .systemTyp(SystemTyp.DCC)
    .adresse(1098)
    .funktion(new FahrzeugFunktion(FG, 1, false, false, false, "Motor"))
    .funktion(new FahrzeugFunktion(BA, 2, true, false, false, "Türenschließen"))
    .funktion(new FahrzeugFunktion(BG, 3, true, true, false, "Signalhorn"))
    .funktion(new FahrzeugFunktion(BG, 5, true, false, false, "Glocke"))
    .funktion(new FahrzeugFunktion(AF, 6, false, false, true, "Geräusche ausblenden"))
    .funktion(new FahrzeugFunktion(AF, 7, false, false, false, "Innenbeleuchtung"))
    .build();

  public static final Fahrzeug[] fahrzeuge = {
    lok103_003,
    lok110_389,
    lok112_491,
    lok151_032,
    lok194_183,
    lok217_001,
    lok217_014,
    lok230_001,
    lok332_262,
    lok430_119,
    lok612_509,
    lokE10_472,
    lokE50_047,
    lokE9103,
    lokV100_1365,
    lokV200_116,
    lokVT_11_5019,
    lokVT_98_9667,
  };

}
