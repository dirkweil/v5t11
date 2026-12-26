package de.gedoplan.v5t11.leitstand.entity.fahrzeug;

import de.gedoplan.baselibs.persistence.entity.SingleIdEntity;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;
import de.gedoplan.v5t11.util.jsonb.JsonbShort;

import java.util.Objects;
import java.util.regex.Pattern;

import jakarta.json.bind.annotation.JsonbTransient;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Cacheable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * Position eines Einzel- oder Zugfahrzeugs, wie von v5t11-fahrzeuge auf dem Topic {@code fahrzeug-position}
 * veröffentlicht. Wird persistiert, damit der Stand einen Neustart überlebt.
 */
@Entity
@Access(AccessType.FIELD)
@Table(name = FahrzeugPosition.TABLE_NAME)
@Cacheable(true)
@NoArgsConstructor
@ToString
public class FahrzeugPosition extends SingleIdEntity<String> {

  public static final String TABLE_NAME = "SW_FAHRZEUG_POSITION";

  private static final Pattern TRENNER = Pattern.compile("[^\\p{L}\\p{N}]+");

  @Getter
  @Setter(onMethod_ = @JsonbShort)
  @Id
  @NotNull
  private String betriebsnummer;

  /** Gleis, auf dem sich das Fahrzeug befindet; {@code null} bedeutet "unbekannt". */
  @Getter
  @Setter(onMethod_ = @JsonbShort)
  private BereichselementId gleisId;

  /** Abstand vom Gleisanfang (in Zählrichtung) bis zur Fahrzeugmitte in mm. */
  @Getter
  @Setter(onMethod_ = @JsonbShort)
  private int abstand;

  /** Vorwärtsfahrt läuft in Zählrichtung des Gleises. */
  @Getter
  @Setter(onMethod_ = @JsonbShort)
  private boolean zaehlrichtung;

  /** Rückwärtsfahrt (letzter Stand). */
  @Getter
  @Setter(onMethod_ = @JsonbShort)
  private boolean rueckwaerts;

  @Getter
  @Setter(onMethod_ = @JsonbShort)
  @Column(name = "LAST_CHANGE_MS")
  private long lastChangeMillis;

  @Override
  @JsonbTransient
  public String getId() {
    return this.betriebsnummer;
  }

  /**
   * Position aus einer empfangenen Meldung übernehmen.
   *
   * @param other Empfangene Position
   * @return {@code true}, falls sich etwas geändert hat
   */
  public boolean copyStatus(FahrzeugPosition other) {
    boolean changed = !Objects.equals(this.gleisId, other.gleisId)
      || this.abstand != other.abstand
      || this.zaehlrichtung != other.zaehlrichtung
      || this.rueckwaerts != other.rueckwaerts;

    this.gleisId = other.gleisId;
    this.abstand = other.abstand;
    this.zaehlrichtung = other.zaehlrichtung;
    this.rueckwaerts = other.rueckwaerts;
    this.lastChangeMillis = other.lastChangeMillis;
    return changed;
  }

  /**
   * Fährt (bzw. fuhr zuletzt) das Fahrzeug in Zählrichtung des Gleises?
   *
   * @return {@code true} bei Fahrt in Zählrichtung
   */
  public boolean isInZaehlrichtungUnterwegs() {
    return this.zaehlrichtung != this.rueckwaerts;
  }

  /**
   * Erster Teil der Betriebsnummer (vor dem ersten Leer- oder Sonderzeichen).
   *
   * @return erster Teil
   */
  public String getBetriebsnummerTeil1() {
    return teile()[0];
  }

  /**
   * Zweiter Teil der Betriebsnummer (Rest nach dem ersten Leer- oder Sonderzeichen), leer falls nicht vorhanden.
   *
   * @return zweiter Teil
   */
  public String getBetriebsnummerTeil2() {
    return teile()[1];
  }

  private String[] teile() {
    String nr = this.betriebsnummer != null ? this.betriebsnummer.strip() : "";
    String[] teile = TRENNER.split(nr, 2);
    return new String[] { teile.length > 0 ? teile[0] : "", teile.length > 1 ? teile[1] : "" };
  }
}
