package de.gedoplan.v5t11.fahrzeuge.persistence;

import de.gedoplan.baselibs.persistence.repository.SingleIdEntityRepository;
import de.gedoplan.v5t11.fahrzeuge.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.util.domain.attribute.BereichselementId;

import java.util.Collection;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

@ApplicationScoped
@Transactional(rollbackOn = Exception.class)
public class GleisRepository extends SingleIdEntityRepository<BereichselementId, Gleis> {

  public List<Gleis> findByBereich(Collection<String> bereiche) {
    if (bereiche.isEmpty()) {
      return List.of();
    }
    return this.entityManager
      .createQuery("select x from Gleis x where x.bereich in ?1", Gleis.class)
      .setParameter(1, bereiche)
      .getResultList();
  }
}
