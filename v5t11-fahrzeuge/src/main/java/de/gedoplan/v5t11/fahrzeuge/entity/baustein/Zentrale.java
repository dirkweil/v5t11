package de.gedoplan.v5t11.fahrzeuge.entity.baustein;

import de.gedoplan.v5t11.util.jsonb.JsonbShort;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@ToString
public class Zentrale {
  @Getter(onMethod_ = @JsonbShort)
  @Setter(onMethod_ = @JsonbShort)
  private volatile boolean gleisspannung;

  @Getter(onMethod_ = @JsonbShort)
  @Setter(onMethod_ = @JsonbShort)
  private volatile boolean kurzschluss;

  public void copyStatus(Zentrale statusZentrale) {
    this.gleisspannung = statusZentrale.gleisspannung;
    this.kurzschluss = statusZentrale.kurzschluss;
  }
}
