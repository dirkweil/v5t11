package de.gedoplan.v5t11.fahrzeuge.entity;

import de.gedoplan.baselibs.utils.xml.XmlConverter;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.Fahrzeug;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugFunktion;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugKonfiguration;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugTyp;
import de.gedoplan.v5t11.fahrzeuge.testenvironment.profile.V5T11Test;
import de.gedoplan.v5t11.util.domain.attribute.SystemTyp;

import java.io.StringReader;
import java.util.stream.Stream;

import jakarta.inject.Inject;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import org.jboss.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import static de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugFunktion.FahrzeugFunktionsGruppe.BG;
import static de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug.FahrzeugFunktion.FahrzeugFunktionsGruppe.FG;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
@TestProfile(V5T11Test.class)
public class FahrzeugTest {

  private static final Fahrzeug lok112_491_6 = Fahrzeug.builder()
    .betriebsnummer("112 491-6")
    .fahrzeugTyp(FahrzeugTyp.LOK)
    .beschreibung("Schnellzuglok")
    .systemTyp(SystemTyp.DCC)
    .adresse(1112)
    .decoderName("Zimo 646")
    .funktion(new FahrzeugFunktion(FG, 1, false, false, false, "Motor"))
    .funktion(new FahrzeugFunktion(BG, 2, true, false, false, "Pfeife lang"))
    .konfiguration(new FahrzeugKonfiguration(17, 192, "Höherwertiger Teil der langen Adresse"))
    .konfiguration(new FahrzeugKonfiguration(18, 0, "Niederwertiger Teil der langen Adresse"))
    .build();

  // XML passend zum o.a. Fahrzeug
  private static final String lok112_491_6XmlString = """
    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
    <fahrzeug>
        <betriebsnummer>112 491-6</betriebsnummer>
        <fahrzeugTyp>LOK</fahrzeugTyp>
        <beschreibung>Schnellzuglok</beschreibung>
        <laenge>0</laenge>
        <motorStartVerzoegerung>0</motorStartVerzoegerung>
        <fahrzeugdecoder>
            <decoderName>Zimo 646</decoderName>
            <decoderAdr>1112@DCC</decoderAdr>
            <funktion maske="1" wert="1">
                <gruppe>FG</gruppe>
                <beschreibung>Motor</beschreibung>
                <impuls>false</impuls>
                <horn>false</horn>
                <fader>false</fader>
                <msvAktivierend>false</msvAktivierend>
                <abvDeaktivierend>false</abvDeaktivierend>
            </funktion>
            <funktion maske="2" wert="2">
                <gruppe>BG</gruppe>
                <beschreibung>Pfeife lang</beschreibung>
                <impuls>true</impuls>
                <horn>false</horn>
                <fader>false</fader>
                <msvAktivierend>false</msvAktivierend>
                <abvDeaktivierend>false</abvDeaktivierend>
            </funktion>
            <konfiguration nr="17" soll="192">
                <beschreibung>Höherwertiger Teil der langen Adresse</beschreibung>
            </konfiguration>
            <konfiguration nr="18" soll="0">
                <beschreibung>Niederwertiger Teil der langen Adresse</beschreibung>
            </konfiguration>
        </fahrzeugdecoder>
        <v-profil/>
    </fahrzeug>
    """;

  // XML in vorletzter Form (kein Element für Fahrzeugdecoder)
  private static final String lok112_491_6XmlString_2 = """
    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
    <fahrzeug>
        <betriebsnummer>112 491-6</betriebsnummer>
        <fahrzeugTyp>LOK</fahrzeugTyp>
        <beschreibung>Schnellzuglok</beschreibung>
        <decoderName>Zimo MX648</decoderName>
        <decoderAdr>1112@DCC</decoderAdr>
        <funktion maske="1" wert="1">
            <gruppe>FG</gruppe>
            <beschreibung>Motor</beschreibung>
            <impuls>false</impuls>
            <horn>false</horn>
            <fader>false</fader>
        </funktion>
        <funktion maske="2" wert="2">
            <gruppe>BG</gruppe>
            <beschreibung>Pfeife lang</beschreibung>
            <impuls>true</impuls>
            <horn>false</horn>
            <fader>false</fader>
        </funktion>
        <konfiguration nr="17" soll="192">
            <beschreibung>Höherwertiger Teil der langen Adresse</beschreibung>
        </konfiguration>
        <konfiguration nr="18" soll="0">
            <beschreibung>Niederwertiger Teil der langen Adresse</beschreibung>
        </konfiguration>
    </fahrzeug>
    """;

  // XML in vorvorletzter Form (kein Element für Fahrzeugdecoder, id statt decoderAdr, decoder statt decoderName)
  private static final String lok112_491_6XmlString_3 = """
    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
    <fahrzeug>
        <betriebsnummer>112 491-6</betriebsnummer>
        <fahrzeugTyp>LOK</fahrzeugTyp>
        <beschreibung>Schnellzuglok</beschreibung>
        <decoder>Zimo MX648</decoder>
        <id>1112@DCC</id>
        <funktion maske="1" wert="1">
            <gruppe>FG</gruppe>
            <beschreibung>Motor</beschreibung>
            <impuls>false</impuls>
            <horn>false</horn>
            <fader>false</fader>
        </funktion>
        <funktion maske="2" wert="2">
            <gruppe>BG</gruppe>
            <beschreibung>Pfeife lang</beschreibung>
            <impuls>true</impuls>
            <horn>false</horn>
            <fader>false</fader>
        </funktion>
        <konfiguration nr="17" soll="192">
            <beschreibung>Höherwertiger Teil der langen Adresse</beschreibung>
        </konfiguration>
        <konfiguration nr="18" soll="0">
            <beschreibung>Niederwertiger Teil der langen Adresse</beschreibung>
        </konfiguration>
    </fahrzeug>
    """;

  @Inject
  Logger logger;

  @BeforeEach
  void setup(TestInfo testInfo) {
    this.logger.infof("----- %s -----", testInfo.getDisplayName());
  }

  @Test
  public void testToXml() throws Exception {

    String xmlString = XmlConverter.toXml(lok112_491_6);
    this.logger.debugf("XML string:\n%s", xmlString);

    assertEquals(lok112_491_6XmlString, xmlString);
  }

  @Test
  public void testGeschwindigkeitsprofilXml() throws Exception {
    Fahrzeug fahrzeug = Fahrzeug.builder()
      .betriebsnummer("112 491-6")
      .fahrzeugTyp(FahrzeugTyp.LOK)
      .systemTyp(SystemTyp.DCC)
      .adresse(1112)
      .build();
    fahrzeug.getGeschwindigkeit().put(1, 2655L);
    fahrzeug.getGeschwindigkeit().put(-1, 3589L);
    fahrzeug.getGeschwindigkeit().put(0, 0L);

    String xmlString = XmlConverter.toXml(fahrzeug);
    String expected = String.join("\n",
      "    <v-profil>",
      "        <v fahrstufe=\"-1\">3589</v>",
      "        <v fahrstufe=\"0\">0</v>",
      "        <v fahrstufe=\"1\">2655</v>",
      "    </v-profil>");
    assertTrue(xmlString.contains(expected), xmlString);

    Fahrzeug gelesen = XmlConverter.fromXml(Fahrzeug.class, new StringReader(xmlString));
    assertEquals(fahrzeug.getGeschwindigkeit(), gelesen.getGeschwindigkeit());
  }

  @ParameterizedTest
  @CsvSource({
    // Stillstand
    "0,  false, 0",
    "0,  true,  0",
    // exakte Stützstellen
    "1,  false, 1000",
    "3,  true,  4500",
    // Interpolation
    "2,  false, 2000",
    "4,  false, 4000",
    "2,  true,  3000",
    // oberhalb der größten Stützstelle
    "10, false, 5000",
    "10, true,  4500",
    // Vorzeichen der Fahrstufe wird ignoriert
    "-3, false, 3000"
  })
  public void testGetGeschwindigkeit(int fahrstufe, boolean rueckwaerts, long erwartet) {
    Fahrzeug fahrzeug = Fahrzeug.builder()
      .betriebsnummer("112 491-6")
      .fahrzeugTyp(FahrzeugTyp.LOK)
      .systemTyp(SystemTyp.DCC)
      .adresse(1112)
      .build();
    fahrzeug.getGeschwindigkeit().put(1, 1000L);
    fahrzeug.getGeschwindigkeit().put(3, 3000L);
    fahrzeug.getGeschwindigkeit().put(5, 5000L);
    fahrzeug.getGeschwindigkeit().put(-1, 1500L);
    fahrzeug.getGeschwindigkeit().put(-3, 4500L);

    assertEquals(erwartet, fahrzeug.getGeschwindigkeit(fahrstufe, rueckwaerts));
  }

  @Test
  public void testGetGeschwindigkeitOhneProfil() {
    Fahrzeug fahrzeug = Fahrzeug.builder()
      .betriebsnummer("112 491-6")
      .fahrzeugTyp(FahrzeugTyp.LOK)
      .systemTyp(SystemTyp.DCC)
      .adresse(1112)
      .build();

    assertEquals(0L, fahrzeug.getGeschwindigkeit(5, false));
    assertEquals(0L, fahrzeug.getGeschwindigkeit(5, true));
  }

  @ParameterizedTest
  @MethodSource("supplyXmlStrings")
  public void testFromXml(String version, String xmlString) throws Exception {
    Fahrzeug fahrzeug = XmlConverter.fromXml(Fahrzeug.class, new StringReader(xmlString));
    this.logger.debugf("fahrzeug: %s", fahrzeug);

    assertEquals(lok112_491_6, fahrzeug);
    assertEquals(lok112_491_6.getBetriebsnummer(), fahrzeug.getBetriebsnummer());
    assertEquals(lok112_491_6.getFahrzeugdecoder().getDecoderAdr(), fahrzeug.getFahrzeugdecoder().getDecoderAdr());
  }

  private static Stream<Arguments> supplyXmlStrings() {
    return Stream.of(
      Arguments.of("aktuell", lok112_491_6XmlString),
      Arguments.of("alt (Decoder* auf Top-Level)", lok112_491_6XmlString_2),
      Arguments.of("alt (id/decoder auf Top-Level)", lok112_491_6XmlString_3)
    );
  }

  private static Fahrzeug msvFahrzeug(boolean msvFunktion, int fktBits) {
    FahrzeugFunktion licht = new FahrzeugFunktion(FG, 1, false, false, false, "Licht");
    FahrzeugFunktion motor = new FahrzeugFunktion(FG, 2, false, false, false, "Motor");
    motor.setMsvAktivierend(msvFunktion);
    Fahrzeug f = Fahrzeug.builder()
      .betriebsnummer("MSV 1")
      .fahrzeugTyp(FahrzeugTyp.LOK)
      .beschreibung("MSV")
      .systemTyp(SystemTyp.DCC)
      .adresse(1)
      .funktion(licht)
      .funktion(motor)
      .build();
    f.getFahrzeugdecoder().setFktBits(fktBits);
    return f;
  }

  @Test
  void msvImmerAktivOhneAktivierendeFunktion() {
    assertTrue(msvFahrzeug(false, 0).isMotorStartVerzoegerungAktiv());
    assertTrue(msvFahrzeug(false, 3).isMotorStartVerzoegerungAktiv());
  }

  @Test
  void msvNurBeiEingeschalteterAktivierenderFunktion() {
    assertFalse(msvFahrzeug(true, 0).isMotorStartVerzoegerungAktiv());
    assertFalse(msvFahrzeug(true, 1).isMotorStartVerzoegerungAktiv());
    assertTrue(msvFahrzeug(true, 2).isMotorStartVerzoegerungAktiv());
  }

  @Test
  void abvDeaktiviertNurBeiEingeschalteterFunktion() {
    Fahrzeug f = msvFahrzeug(false, 0);
    assertFalse(f.isAbvDeaktiviert());
    f.getFahrzeugdecoder().getFunktionen().get(1).setAbvDeaktivierend(true);
    assertFalse(f.isAbvDeaktiviert());
    f.getFahrzeugdecoder().setFktBits(1);
    assertFalse(f.isAbvDeaktiviert());
    f.getFahrzeugdecoder().setFktBits(2);
    assertTrue(f.isAbvDeaktiviert());
  }
}
