package de.gedoplan.v5t11.leitstand.entity.fahrstrasse;

import de.gedoplan.v5t11.leitstand.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.leitstand.entity.fahrweg.Weiche;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;
import de.gedoplan.v5t11.util.domain.attribute.FahrstrassenReservierungsTyp;
import de.gedoplan.v5t11.util.domain.attribute.FahrstrassenelementTyp;
import de.gedoplan.v5t11.util.domain.entity.Bereichselement;
import de.gedoplan.v5t11.util.jsonb.JsonbShort;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.json.bind.annotation.JsonbTransient;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Convert;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Access(AccessType.FIELD)
@Table(name = Fahrstrasse.TABLE_NAME)
@NoArgsConstructor
public class Fahrstrasse extends Bereichselement {

  public static final String TABLE_NAME = "SW_FAHRSTRASSE";
  public static final String TABLE_NAME_ELEMENTE = "SW_FAHRSTRASSE_ELEMENTE";

  /**
   * Liste der Fahrstrassenelemente. Beginnt und endet immer mit einem Gleis.
   */
  @Getter
  @Setter
  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = TABLE_NAME_ELEMENTE)
  private List<Fahrstrassenelement> elemente = new ArrayList<>();

  /**
   * Falls reserviert, Typ der Reservierung, sonst <code>null</code>.
   */
  @Getter(onMethod_ = @JsonbShort)
  @Setter(onMethod_ = @JsonbShort)
  @Convert(converter = FahrstrassenReservierungsTyp.Adapter4Jpa.class)
  private FahrstrassenReservierungsTyp reservierungsTyp = FahrstrassenReservierungsTyp.UNRESERVIERT;

  @Getter(onMethod_ = @JsonbShort)
  @Setter(onMethod_ = @JsonbShort)
  private int teilFreigabeAnzahl = 0;

  private static final Pattern PATTERN_ELEMENT = Pattern.compile("([^\\p{Alnum}]*)(\\p{Alnum}+)");
  private static final Pattern PATTERN_WEICHENGLEIS = Pattern.compile("W\\d+");

  /**
   * Verkürzten Namen für die Anzeige liefern.
   * <p>
   * Der Name besteht aus Gleisnamen, die durch nicht-alphanumerische Zeichen getrennt sind (z. B. '-' oder '+' bei zusammengefassten
   * Weichengleisen wie "W1+W2"). Weichengleise (W gefolgt von Ziffern) werden entfernt. Die übrigen Elemente werden mit '-' verbunden;
   * lediglich '.' (Bereich.Gleis) bleibt erhalten.
   * Beispiel: "9a-W1+W2-105-W4-8a" ergibt "9a-105-8a", "1004-W1006+1007+W1008-1009" ergibt "1004-1007-1009".
   *
   * @return verkürzter Name
   */
  @JsonbTransient
  public String getShortName() {
    String name = getName();
    StringBuilder sb = new StringBuilder();
    Matcher matcher = PATTERN_ELEMENT.matcher(name);
    while (matcher.find()) {
      String element = matcher.group(2);
      if (PATTERN_WEICHENGLEIS.matcher(element).matches()) {
        continue;
      }

      if (!sb.isEmpty()) {
        sb.append(matcher.group(1).endsWith(".") ? '.' : '-');
      }
      sb.append(element);
    }

    return sb.isEmpty() ? name : sb.toString();
  }

  public Fahrstrassenelement getElement(Gleis gleis, boolean nurReserviert) {
    return getElement(gleis.getId(), FahrstrassenelementTyp.GLEIS, nurReserviert);
  }

  public Fahrstrassenelement getElement(Weiche weiche, boolean nurReserviert) {
    return getElement(weiche.getId(), FahrstrassenelementTyp.WEICHE, nurReserviert);
  }

  private Fahrstrassenelement getElement(BereichselementId elementId, FahrstrassenelementTyp elementTyp, boolean nurReserviert) {
    if (nurReserviert && this.reservierungsTyp == FahrstrassenReservierungsTyp.UNRESERVIERT) {
      return null;
    }

    int idx = 0;
    for (Fahrstrassenelement fe : getElemente()) {
      if (!fe.isSchutz()) {
        if (!nurReserviert || idx >= this.teilFreigabeAnzahl) {
          if (fe.getTyp() == elementTyp && fe.getId().equals(elementId)) {
            return fe;
          }
        }
      }

      ++idx;
    }

    return null;
  }
}
