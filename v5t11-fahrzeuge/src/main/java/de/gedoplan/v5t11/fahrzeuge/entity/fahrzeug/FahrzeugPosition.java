package de.gedoplan.v5t11.fahrzeuge.entity.fahrzeug;

import de.gedoplan.baselibs.persistence.entity.SingleIdEntity;
import de.gedoplan.baselibs.utils.inject.InjectionUtil;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;
import de.gedoplan.v5t11.util.jsonb.JsonbShort;
import jakarta.json.bind.annotation.JsonbTransient;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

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
  @Getter
  @Setter
  @JsonbTransient
  private BereichselementId gleisId;

  /**
   * Abstand vom Beginn des Gleises.
   * Gemessen in mm vom Beginn des Gleises (in Zählrichtung) zur Mitte des Fahrzeugs.
   */
  @Getter
  @Setter
  @JsonbTransient
  private int abstand;

  /**
   * Ist das Fahrzeug in Zählrichtung auf dem Gleis?
   * Ein Fahrzeug ist in Zählrichtung, wenn es bei Vorwärtsfahrt in Zählrichtung fährt.
   */
  @Getter
  @Setter
  @JsonbTransient
  private boolean zaehlrichtung;

  @OneToOne(mappedBy = "position")
  @JsonbTransient
  private Fahrzeug fahrzeug;

  public FahrzeugPosition(String betriebsnummer) {
    this.betriebsnummer = betriebsnummer;
    this.zaehlrichtung = true;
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
