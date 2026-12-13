package de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug;

import de.gedoplan.v5t11.util.domain.attribute.DecoderAdr;
import de.gedoplan.v5t11.util.domain.attribute.SystemTyp;
import de.gedoplan.v5t11.util.jsonb.JsonbShort;

import java.util.List;

import jakarta.json.bind.annotation.JsonbTransient;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.OrderBy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlTransient;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.Singular;

@Embeddable
@Access(AccessType.FIELD)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@XmlRootElement
@XmlAccessorType(XmlAccessType.FIELD)
public class Fahrzeugdecoder {

  public static final String TABLE_NAME_FUNKTIONEN = "FZ_FAHRZEUG_FUNKTION";
  public static final String TABLE_NAME_KONFIGURATIONEN = "FZ_FAHRZEUG_KONFIGURATION";

  // Decoder ist aktiv, d. h. in der Zentrale angemeldet
  @Getter
  @Setter(onMethod_ = @JsonbShort)
  @XmlTransient
  private boolean aktiv;

  // Aktuelle Fahrstufe
  @Getter
  @Setter(onMethod_ = @JsonbShort)
  @XmlTransient
  private int fahrstufe;

  @AssertTrue(message = "Ungültige Fahrstufe")
  @JsonbTransient
  boolean isfahrstufeValid() {
    return this.fahrstufe >= 0 && this.fahrstufe <= this.decoderAdr.getSystemTyp().getMaxFahrstufe();
  }

  // Rückwärtsfahrt
  @Getter
  @Setter(onMethod_ = @JsonbShort)
  @XmlTransient
  private boolean rueckwaerts;

  // Fahrlicht
  @Getter
  @Setter(onMethod_ = @JsonbShort)
  @XmlTransient
  private boolean licht;

  // Status der Funktionen (pro Funktion 1 Bit, nur 16 Bits relevant)
  @Column(name = "FKT_BITS", nullable = false)
  @Getter
  @Setter(onMethod_ = @JsonbShort)
  @XmlTransient
  private int fktBits;

  // Letzte Statusänderung
  @Getter(onMethod_ = @JsonbShort)
  @Setter(onMethod_ = @JsonbShort)
  @XmlTransient
  private long lastChangeMillis;

  @Getter
  @Setter
  private String decoderName;

  @Getter(onMethod_ = @JsonbShort)
  @Setter(onMethod_ = @JsonbShort)
  @NotNull
  private DecoderAdr decoderAdr;

  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = TABLE_NAME_FUNKTIONEN)
  @Getter
  @XmlElement(name = "funktion")
  private List<@NotNull FahrzeugFunktion> funktionen;

  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = TABLE_NAME_KONFIGURATIONEN)
  @OrderBy("nr")
  @Getter
  @XmlElement(name = "konfiguration")
  private List<@NotNull @Valid FahrzeugKonfiguration> konfigurationen;

  //  public FahrzeugDecoder() {
  //    this.funktionen = new ArrayList<>();
  //    this.konfigurationen = new ArrayList<>();
  //  }

  public Fahrzeugdecoder(String decoderName, DecoderAdr decoderAdr, List<FahrzeugFunktion> funktionen, List<FahrzeugKonfiguration> konfigurationen) {
    this.decoderName = decoderName;
    this.decoderAdr = decoderAdr;
    this.funktionen = funktionen;
    this.konfigurationen = konfigurationen;
  }

  @Builder
  public Fahrzeugdecoder(String decoderName, @NotNull SystemTyp systemTyp, int adresse,
    @Singular("funktion") List<FahrzeugFunktion> funktionen,
    @Singular("konfiguration") List<FahrzeugKonfiguration> konfigurationen) {
    this(decoderName, new DecoderAdr(systemTyp, adresse), funktionen, konfigurationen);
  }

  /**
   * Funktionen und Konfigurationen entfernen (z. B. beim Wechsel auf Systemtyp NONE).
   */
  public void clearFunktionenUndKonfigurationen() {
    this.funktionen.clear();
    this.konfigurationen.clear();
    this.fktBits = 0;
  }

  /**
   * Anfahrverzögerung (Beschleunigungszeit) laut Decoder-Konfiguration.
   * DCC: CV 3, SX2: Par 11; sonst bzw. ohne Konfiguration 0.
   *
   * @return Konfigurationswert (ca. Sekunden von Stillstand bis zur max. Fahrstufe)
   */
  @JsonbTransient
  public int getAbvBeschleunigung() {
    return getAbv(3, 11);
  }

  /**
   * Bremsverzögerung laut Decoder-Konfiguration.
   * DCC: CV 4, SX2: Par 12; sonst bzw. ohne Konfiguration 0.
   *
   * @return Konfigurationswert (ca. Sekunden von der max. Fahrstufe bis zum Stillstand)
   */
  @JsonbTransient
  public int getAbvBremsung() {
    return getAbv(4, 12);
  }

  private int getAbv(int dccCv, int sx2Par) {
    if (this.decoderAdr == null || this.decoderAdr.getSystemTyp() == null) {
      return 0;
    }
    return switch (this.decoderAdr.getSystemTyp()) {
      case DCC -> getKonfigurationSoll(dccCv);
      case SX2 -> getKonfigurationSoll(sx2Par);
      default -> 0;
    };
  }

  private int getKonfigurationSoll(int nr) {
    if (this.konfigurationen == null) {
      return 0;
    }
    for (FahrzeugKonfiguration konfiguration : this.konfigurationen) {
      if (konfiguration.getNr() != null && konfiguration.getNr() == nr) {
        return konfiguration.getSoll() != null ? Math.max(konfiguration.getSoll(), 0) : 0;
      }
    }
    return 0;
  }

  public boolean copyStatus(Fahrzeugdecoder from) {
    if (this.lastChangeMillis >= from.lastChangeMillis) {
      return false;
    }
    
    boolean changed = (this.aktiv != from.aktiv);
    this.aktiv = from.aktiv;

    changed |= (this.fahrstufe != from.fahrstufe);
    this.fahrstufe = from.fahrstufe;

    changed |= (this.fktBits != from.fktBits);
    this.fktBits = from.fktBits;

    changed |= (this.licht != from.licht);
    this.licht = from.licht;

    changed |= (this.rueckwaerts != from.rueckwaerts);
    this.rueckwaerts = from.rueckwaerts;

    if (changed) {
      this.lastChangeMillis = from.lastChangeMillis;
    }

    return changed;
  }

}
