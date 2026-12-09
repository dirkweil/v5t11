package de.gedoplan.v5t11.util.domain.attribute;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
@Getter
public enum SystemTyp {
  SX1(31, "Par"),
  SX2(127, "Par"),
  DCC(126, "CV"),
  /** Kein Decoder (z. B. Wagen ohne Decoder). */
  NONE(0, "");

  private int maxFahrstufe;
  private String konfigWertBezeichnung;

  /**
   * Gibt es bei diesem Systemtyp einen Decoder?
   *
   * @return {@code false} für {@link #NONE}
   */
  public boolean isDecoder() {
    return this != NONE;
  }

}
