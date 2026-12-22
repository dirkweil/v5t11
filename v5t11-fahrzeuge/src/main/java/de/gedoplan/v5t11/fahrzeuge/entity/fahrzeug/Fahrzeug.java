package de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import com.vaadin.flow.component.dnd.EffectAllowed;

import de.gedoplan.baselibs.persistence.entity.SingleIdEntity;
import de.gedoplan.baselibs.utils.inject.InjectionUtil;
import de.gedoplan.v5t11.util.domain.attribute.DecoderAdr;
import de.gedoplan.v5t11.util.domain.attribute.SystemTyp;
import de.gedoplan.v5t11.util.jsonb.JsonbShort;
import jakarta.json.bind.annotation.JsonbTransient;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.validation.constraints.NotNull;
import jakarta.xml.bind.Marshaller;
import jakarta.xml.bind.Unmarshaller;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlElementWrapper;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlTransient;
import jakarta.xml.bind.annotation.XmlValue;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.Singular;

@Entity
@Access(AccessType.FIELD)
@Table(name = Fahrzeug.TABLE_NAME)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@XmlRootElement
@XmlAccessorType(XmlAccessType.FIELD)
public class Fahrzeug extends SingleIdEntity<String> {

  public static final String TABLE_NAME = "FZ_FAHRZEUG";
  public static final String TABLE_NAME_GESCHWINDIGKEIT = "FZ_FAHRZEUG_GESCHWINDIGKEIT";

  @Getter(onMethod_ = @JsonbShort)
  @Setter
  @NotNull
  @Id
  private String betriebsnummer;

  // Fahrzeug ist/wird gelöscht
  // nur für temporäre Benachrichtigung; wird nicht in der DB gespeichert
  @Getter(onMethod_ = @JsonbShort)
  @Setter
  @Transient
  @XmlTransient
  private boolean removed;

  @Getter
  @Setter
  @XmlTransient
  @JsonbTransient
  @OneToMany(fetch = FetchType.EAGER)
  @JoinColumn(name = "zugfahrzeug_betriebsnummer")
  @OrderColumn(name = "fahrzeug_reihenfolge")
  private List<Fahrzeug> gezogeneFahrzeuge = new ArrayList<>();

  @Getter
  @XmlTransient
  @JsonbTransient
  @ManyToOne
  @JoinColumn(name = "zugfahrzeug_betriebsnummer", insertable = false, updatable = false)
  private Fahrzeug zugFahrzeug;

  /**
   * Ausrichtung des Fahrzeugs im Zug (auch für das Zugfahrzeug selbst).
   * <p>
   * Bezugsrichtung ist die Zugrichtung, d. h. die Richtung vom Ende der Kette gezogener Fahrzeuge zum Zugfahrzeug.
   * <code>true</code> bedeutet, dass die Vorwärtsrichtung des Fahrzeugs entgegen dieser Zugrichtung zeigt.
   * <p>
   * Der Standard (alle <code>false</code>) beschreibt ein Zugfahrzeug vorn mit hinten angekuppelten, gleich
   * ausgerichteten Fahrzeugen. Sind die gezogenen Fahrzeuge vorne am Zugfahrzeug angekuppelt, ist das Flag des
   * Zugfahrzeugs <code>true</code>.
   */
  @Getter
  @Setter
  @XmlTransient
  @JsonbTransient
  @Column(name = "ZUG_GEGENLAEUFIG")
  private boolean zugGegenlaeufig;

  /**
   * Typ des Fahrzeugs (Lok, Wagen, ...).
   */
  @Setter
  @Getter
  @Enumerated(EnumType.STRING)
  @NotNull
  private FahrzeugTyp fahrzeugTyp;

  @Getter
  @Setter
  private String beschreibung;

  /**
   * Länge des Fahrzeugs in mm.
   */
  @Getter
  @Setter
  @JsonbTransient
  private int laenge;

  /**
   * Motorstartverzögerung in ms.
   * Zeit zwischen dem Erhöhen der Fahrstufe von 0 und dem tatsächlichen Anfahren des Motors
   * (z. B. wegen eines Anlauf-Sounds des Sound-Decoders).
   */
  @Getter
  @Setter
  @JsonbTransient
  @Column(name = "MOTOR_START_VERZOEGERUNG")
  private int motorStartVerzoegerung;

  @Lob
  @Getter
  @Setter
  @XmlTransient
  @JsonbTransient
  private Serializable image;

  @Getter(onMethod_ = @JsonbShort)
  @Setter
  private Fahrzeugdecoder fahrzeugdecoder;

  /**
   * Ist die Motorstartverzögerung aktuell wirksam?
   * Sie ist es, wenn mindestens eine sie aktivierende Funktion eingeschaltet ist.
   * Hat das Fahrzeug keine solche Funktion, ist sie immer wirksam.
   *
   * @return {@code true}, wenn die Motorstartverzögerung zu berücksichtigen ist
   */
  @JsonbTransient
  public boolean isMotorStartVerzoegerungAktiv() {
    if (!hatDecoder() || this.fahrzeugdecoder.getFunktionen() == null) {
      return true;
    }
    boolean gefunden = false;
    for (FahrzeugFunktion f : this.fahrzeugdecoder.getFunktionen()) {
      if (f.isMsvAktivierend()) {
        gefunden = true;
        if ((this.fahrzeugdecoder.getFktBits() & f.getMaske()) == f.getWert()) {
          return true;
        }
      }
    }
    return !gefunden;
  }

  /**
   * Ist die Anfahr- und Bremsverzögerung (ABV) durch eine eingeschaltete Funktion deaktiviert?
   *
   * @return {@code true}, wenn mindestens eine die ABV deaktivierende Funktion eingeschaltet ist
   */
  @JsonbTransient
  public boolean isAbvDeaktiviert() {
    if (!hatDecoder() || this.fahrzeugdecoder.getFunktionen() == null) {
      return false;
    }
    for (FahrzeugFunktion f : this.fahrzeugdecoder.getFunktionen()) {
      if (f.isAbvDeaktivierend() && (this.fahrzeugdecoder.getFktBits() & f.getMaske()) == f.getWert()) {
        return true;
      }
    }
    return false;
  }

  /**
   * Hat das Fahrzeug einen echten Decoder? Bei Systemtyp {@link SystemTyp#NONE} (z. B. Wagen) ist das nicht der Fall.
   *
   * @return {@code true}, wenn ein Decoder mit Adresse und Systemtyp ungleich NONE vorhanden ist
   */
  public boolean hatDecoder() {
    return this.fahrzeugdecoder != null
      && this.fahrzeugdecoder.getDecoderAdr() != null
      && this.fahrzeugdecoder.getDecoderAdr().getSystemTyp() != null
      && this.fahrzeugdecoder.getDecoderAdr().getSystemTyp().isDecoder();
  }

  /**
   * Geschwindigkeitsprofil.
   * Pro Fahrstufe ein Wert in µm/s.
   * Positive Keys gelten für Vorwärtsfahrt, negative für Rückwärtsfahrt.
   */
  @Getter
  @XmlTransient
  @JsonbTransient
  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = Fahrzeug.TABLE_NAME_GESCHWINDIGKEIT)
  private Map<Integer, Long> geschwindigkeit = new HashMap<>();

  /**
   * XML-Darstellung des Geschwindigkeitsprofils.
   * Wird nur für (Un-)Marshalling genutzt: beforeMarshal füllt es aus {@link #geschwindigkeit},
   * afterUnmarshal überträgt es dorthin.
   */
  @XmlElementWrapper(name = "v-profil")
  @XmlElement(name = "v")
  @Transient
  @JsonbTransient
  private List<VEintrag> vProfil;

  @Getter 
  @OneToOne(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
  @PrimaryKeyJoinColumn 
  @XmlTransient 
  @JsonbTransient
  private FahrzeugPosition position;

  public Fahrzeug(String betriebsnummer) {
    this.betriebsnummer = betriebsnummer;
    this.position = new FahrzeugPosition(betriebsnummer);
  }

  public Fahrzeug(String betriebsnummer, FahrzeugTyp fahrzeugTyp, String beschreibung, int laenge, String decoderName,
      DecoderAdr decoderAdr, List<FahrzeugFunktion> funktionen,
      List<FahrzeugKonfiguration> konfigurationen) {
    this(betriebsnummer);
    this.fahrzeugTyp = fahrzeugTyp;
    this.beschreibung = beschreibung;
    this.laenge = laenge;
    this.fahrzeugdecoder = new Fahrzeugdecoder(decoderName, decoderAdr, funktionen, konfigurationen);
  }

  @Builder
  public Fahrzeug(String betriebsnummer, FahrzeugTyp fahrzeugTyp, String beschreibung, int laenge, String decoderName,
      @NotNull SystemTyp systemTyp, int adresse,
      @Singular("funktion") List<FahrzeugFunktion> funktionen,
      @Singular("konfiguration") List<FahrzeugKonfiguration> konfigurationen) {
    this(betriebsnummer, fahrzeugTyp, beschreibung, laenge, decoderName, new DecoderAdr(systemTyp, adresse), funktionen,
        konfigurationen);
  }

  @Override
  @JsonbTransient
  public String getId() {
    return this.betriebsnummer;
  }

  public void injectFields() {
    InjectionUtil.injectFields(this);
  }

  /**
   * Modellgeschwindigkeit für eine (vorzeichenlose) Fahrstufe in µm/s ermitteln.
   * Fehlende Stützstellen werden linear interpoliert; oberhalb der größten Stützstelle gilt deren Wert.
   *
   * @param fahrstufe        Fahrstufe
   * @param rueckwaerts      Gibt an, ob das Fahrzeug rückwärts fährt 
   * @return Geschwindigkeit in µm/s; 0 bei Fahrstufe 0 oder fehlendem Profil
   */
  public long getGeschwindigkeit(int fahrstufe, boolean rueckwaerts) {
    // Stillstand
    if (fahrstufe == 0) {
      return 0;
    }

    // fahrstufe/rueckwaerts in vorzeichenbehaftete Fahrstufe umrechnen
    int fs = Math.abs(fahrstufe);
    if (rueckwaerts) {
      fs = -fs;
    }

    // zugehörige Geschwindigkeit aus dem Profil ermitteln
    Long v = this.geschwindigkeit.get(fs);
    if (v != null) {
      return v;
    }

    // bei fehlendem Profileintrag Interpolation versuchen
    TreeMap<Integer, Long> profil = new TreeMap<>(this.geschwindigkeit);
    Map.Entry<Integer, Long> low = profil.floorEntry(fs);
    Map.Entry<Integer, Long> high = profil.ceilingEntry(fs);
    if (high == null) {
      return low!=null ? low.getValue() : 0L;
    }
    if (low == null) {
      return high.getValue();
    }
    return low.getValue() + (high.getValue() - low.getValue()) * (fs - low.getKey()) / (high.getKey() - low.getKey());
  }

  /*
   * Die folgenden Methoden dienen dazu, die alte XML-Form (bevor Betriebsnummer ID wurde)
   * noch lesen zu können.
   */

  /*
   * Das Element decoderName liegt jetzt in fahrzeugdecoder.
   * Der Getter liefert immer null, damit es im generierten XML nicht vorkommt.
   * Der Setter speichert den Wert in fahrzeugdecoder.decoderName.
   */
  @XmlElement(name = "decoderName")
  private String getOldDecoderName() {
    return null;
  }

  private void setOldDecoderName(String decoderName) {
    if (this.fahrzeugdecoder == null) {
      this.fahrzeugdecoder = createFahrzeugdecoder();
    }
    this.fahrzeugdecoder.setDecoderName(decoderName);
  }

  /*
   * Das Element decoderName hieß noch früher einmal decoder.
   * Der Getter liefert immer null, damit es im generierten XML nicht vorkommt.
   * Der Setter speichert den Wert in fahrzeugdecoder.decoderName.
   */
  @XmlElement(name = "decoder")
  private String getDecoderNameFromOldDecoderElement() {
    return null;
  }

  @SuppressWarnings("unused")
  private void setDecoderNameFromOldDecoderElement(String decoderName) {
    setOldDecoderName(decoderName);
  }

  /*
   * Das Element decoderAdr liegt jetzt in fahrzeugdecoder.
   * Der Getter liefert immer null, damit es im generierten XML nicht vorkommt.
   * Der Setter speichert den Wert in fahrzeugdecoder.decoderAdr.
   */
  @XmlElement(name = "decoderAdr")
  private String getOldDecoderAdr() {
    return null;
  }

  private void setOldDecoderAdr(String decoderAdrString) {
    if (this.fahrzeugdecoder == null) {
      this.fahrzeugdecoder = createFahrzeugdecoder();
    }
    this.fahrzeugdecoder.setDecoderAdr(DecoderAdr.fromString(decoderAdrString));
  }

  /*
   * Das Element decoderAdr hieß noch früher einmal id.
   * Der Getter liefert immer null, damit es im generierten XML nicht vorkommt.
   * Der Setter speichert den Wert in fahrzeugdecoder.decoderName.
   */
  @XmlElement(name = "id")
  private String getDecoderAdrFromOldIdElement() {
    return null;
  }

  @SuppressWarnings("unused")
  private void setDecoderAdrFromOldIdElement(String decoderAdrString) {
    setOldDecoderAdr(decoderAdrString);
  }

  /*
   * Die Elemente funktion und konfiguration liegen jetzt
   * in fahrzeugdecoder.
   * Listenelemente haben keinen Setter. Daher werden die
   * alten Werte in transiente Attribute angenommen und
   * in afterUnmarshal umgespeichert.
   * Bei einer Serialisierung sind die Werte null und tauchen
   * somit nicht im generierten XML auf.
   */
  @XmlElement(name = "funktion")
  @Transient
  private List<FahrzeugFunktion> oldFunktionen;

  @XmlElement(name = "konfiguration")
  @Transient
  private List<FahrzeugKonfiguration> oldKonfigurationen;

  @SuppressWarnings("unused")
  private void beforeMarshal(Marshaller marshaller) {
    this.vProfil = this.geschwindigkeit.entrySet().stream()
        .sorted(Map.Entry.comparingByKey())
        .map(e -> new VEintrag(e.getKey(), e.getValue()))
        .collect(Collectors.toCollection(ArrayList::new));
  }

  @SuppressWarnings("unused")
  private void afterMarshal(Marshaller marshaller) {
    this.vProfil = null;
  }

  @SuppressWarnings("unused")
  private void afterUnmarshal(Unmarshaller unmarshaller, Object parent) {
    if (this.position == null) {
      this.position = new FahrzeugPosition(this.betriebsnummer);
    }

    if (this.vProfil != null) {
      this.vProfil.forEach(e -> this.geschwindigkeit.put(e.fahrstufe, e.v));
      this.vProfil = null;
    }

    if (this.fahrzeugTyp == null) {
      this.fahrzeugTyp = this.betriebsnummer.startsWith("RW-")
          ? FahrzeugTyp.WAGEN
          : this.betriebsnummer.endsWith("est")
              ? FahrzeugTyp.SONSTIGES
              : FahrzeugTyp.LOK;
    }

    if (this.oldFunktionen != null) {
      if (this.fahrzeugdecoder == null) {
        this.fahrzeugdecoder = createFahrzeugdecoder();
      }
      if (this.fahrzeugdecoder.getFunktionen().isEmpty()) {
        this.fahrzeugdecoder.getFunktionen().addAll(oldFunktionen);
      }
      this.oldFunktionen = null;
    }

    if (this.oldKonfigurationen != null) {
      if (this.fahrzeugdecoder == null) {
        this.fahrzeugdecoder = createFahrzeugdecoder();
      }
      if (this.fahrzeugdecoder.getKonfigurationen().isEmpty()) {
        this.fahrzeugdecoder.getKonfigurationen().addAll(oldKonfigurationen);
      }
      this.oldKonfigurationen = null;
    }
  }

  private Fahrzeugdecoder createFahrzeugdecoder() {
    return new Fahrzeugdecoder(null, null, new ArrayList<>(), new ArrayList<>());
  }

  /**
   * Eintrag des Geschwindigkeitsprofils in der XML-Darstellung:
   * <code>&lt;v fahrstufe="-1"&gt;3589&lt;/v&gt;</code>.
   */
  @NoArgsConstructor
  @AllArgsConstructor
  @XmlAccessorType(XmlAccessType.FIELD)
  private static class VEintrag {
    @XmlAttribute
    int fahrstufe;

    @XmlValue
    long v;
  }

}
