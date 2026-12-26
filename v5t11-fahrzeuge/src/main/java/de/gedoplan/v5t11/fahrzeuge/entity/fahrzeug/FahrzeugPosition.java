package de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug;

import de.gedoplan.baselibs.persistence.entity.SingleIdEntity;
import de.gedoplan.baselibs.utils.inject.InjectionUtil;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;
import de.gedoplan.v5t11.util.jsonb.JsonbShort;
import jakarta.json.bind.annotation.JsonbTransient;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * FahrzeugPosition.
 * Enthält zu einem Fahrzeug seine letzte bekannte Position, Fahrstufe und Richtung.
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = FahrzeugPosition.TABLE_NAME)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FahrzeugPosition extends SingleIdEntity<String> {

  public static final String TABLE_NAME = "FZ_FAHRZEUG_POSITION";

  @Getter(onMethod_ = @JsonbShort)
  @Setter
  @NotNull
  @Id
  private String betriebsnummer;

  /**
   * Id des Gleises, auf dem sich das Fahrzeug befindet.
   * <code>null</code> bedeutet "unbekannt".
   */
  @Getter(onMethod_ = @JsonbShort)
  @Setter
  private BereichselementId gleisId;

  /**
   * Abstand vom Beginn des Gleises.
   * Gemessen in mm vom Beginn des Gleises (in Zählrichtung) zur Mitte des Fahrzeugs.
   */
  @Getter(onMethod_ = @JsonbShort)
  @Setter
  private int abstand;

  /**
   * Ist das Fahrzeug in Zählrichtung auf dem Gleis?
   * Ein Fahrzeug ist in Zählrichtung, wenn es bei Vorwärtsfahrt in Zählrichtung fährt.
   */
  @Getter(onMethod_ = @JsonbShort)
  @Setter
  private boolean zaehlrichtung;

  // Fahrstufe (letzter Stand), 0 falls nicht aktiv
  @Getter
  @Setter
  @JsonbTransient 
  private int fahrstufe;

  // Rückwärtsfahrt (letzter Stand)
  @Getter(onMethod_ = @JsonbShort)
  @Setter
  private boolean rueckwaerts;

  // Tatsächliche Fahrstufe zum Zeitpunkt lastChangeMillis, vorzeichenbehaftet (negativ: rückwärts).
  // Sie läuft wegen der Anfahr-/Bremsverzögerung (ABV) der Soll-Fahrstufe (fahrstufe/rueckwaerts) hinterher.
  // null (z. B. bei bestehenden Datensätzen) bedeutet: entspricht dem Soll.
  @JsonbTransient
  @Column(name = "IST_FAHRSTUFE")
  private Double istFahrstufe;

  // Letzte Änderung in Millis seit 1970
  @Getter(onMethod_ = @JsonbShort)
  @Setter
  @Column(name = "LAST_CHANGE_MS")
  private long lastChangeMillis;

  // Zeitpunkt (Millis seit 1970), ab dem sich das Fahrzeug nach einem Anfahren tatsächlich bewegt (Motorstartverzögerung); 0 = keine
  @Getter
  @Setter
  @JsonbTransient
  @Column(name = "BEWEGUNG_AB_MS")
  private long bewegungAbMillis;

  // Zugehöriges Fahrzeug (Mapping über Betriebsnummer)
  @Getter
  @OneToOne(mappedBy = "position")
  @JsonbTransient
  private Fahrzeug fahrzeug;

  public FahrzeugPosition(String betriebsnummer) {
    this.betriebsnummer = betriebsnummer;
    this.zaehlrichtung = true;
  }

  /**
   * Tatsächliche Fahrstufe, vorzeichenbehaftet (negativ: rückwärts).
   * Ohne gespeicherten Wert gilt die Soll-Fahrstufe.
   */
  @JsonbTransient
  public double getIstFahrstufe() {
    if (this.istFahrstufe != null) {
      return this.istFahrstufe;
    }
    return this.rueckwaerts ? -this.fahrstufe : this.fahrstufe;
  }

  public void setIstFahrstufe(double istFahrstufe) {
    this.istFahrstufe = istFahrstufe;
  }

  @Override
  @JsonbTransient
  public String getId() {
    return this.betriebsnummer;
  }

  public void injectFields() {
    InjectionUtil.injectFields(this);
  }

}
