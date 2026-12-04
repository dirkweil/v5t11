package de.gedoplan.v5t11.parcours.entity.fahrstrasse;

import de.gedoplan.v5t11.parcours.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.parcours.persistence.GleisRepository;
import de.gedoplan.v5t11.util.domain.attribute.FahrstrassenelementTyp;

import jakarta.inject.Inject;
import jakarta.json.bind.annotation.JsonbTransient;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;

import lombok.NoArgsConstructor;

@XmlAccessorType(XmlAccessType.NONE)
@NoArgsConstructor
public class FahrstrassenGleis extends Fahrstrassenelement {

  @Inject
  GleisRepository gleisRepository;

  public FahrstrassenGleis(String bereich, String name, boolean zaehlrichtung) {
    super(bereich, name, zaehlrichtung);
  }

  @Override
  @JsonbTransient
  public boolean isSchutz() {
    return false;
  }

  @Override
  @JsonbTransient
  public Gleis getFahrwegelement() {
    return this.gleisRepository
      .findById(getId())
      .orElseThrow(() -> new IllegalStateException("Gleis nicht vorhanden: " + getId()));
  }

  @Override
  public void createFahrwegelement() {
    if (this.gleisRepository.findById(getId()).isEmpty()) {
      this.gleisRepository.persist(new Gleis(getBereich(), getName()));
    }
  }

  @Override
  @JsonbTransient
  public int getRank() {
    return 1;
  }

  @Override
  public FahrstrassenelementTyp getTyp() {
    return FahrstrassenelementTyp.GLEIS;
  }
}
