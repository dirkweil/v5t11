package de.gedoplan.v5t11.status.service;

import de.gedoplan.v5t11.status.entity.Steuerung;
import de.gedoplan.v5t11.status.entity.fahrweg.Gleis;
import de.gedoplan.v5t11.status.testenvironment.profile.V5T11Test;
import de.gedoplan.v5t11.status.webservice.GleisResource;

import java.util.List;

import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.core.Response;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;

@QuarkusTest
@TestProfile(V5T11Test.class)
public class GleisBesetztAbgleichTest {

  @Inject
  Steuerung steuerung;

  @Inject
  GleisBesetztAbgleich abgleich;

  @Inject
  GleisResource gleisResource;

  @Test
  public void test_abgleich_aendert_nur_differenzen() {
    List<Gleis> gleise = List.copyOf(this.steuerung.getGleise());
    assertThat("Testgleise", gleise.size() >= 2, is(true));
    Gleis g1 = gleise.get(0);
    Gleis g2 = gleise.get(1);

    this.abgleich.abgleichen(List.of());
    assertThat(this.abgleich.abgleichen(List.of(g1.getId().toString())), is(1));
    assertThat(g1.isBesetzt(), is(true));
    assertThat(g2.isBesetzt(), is(false));

    // idempotent
    assertThat(this.abgleich.abgleichen(List.of(g1.getId().toString())), is(0));

    // g1 wird frei, g2 besetzt
    assertThat(this.abgleich.abgleichen(List.of(g2.getId().toString())), is(2));
    assertThat(g1.isBesetzt(), is(false));
    assertThat(g2.isBesetzt(), is(true));

    this.abgleich.abgleichen(List.of());
    assertThat(this.steuerung.getGleise().stream().filter(Gleis::isBesetzt).toList(), hasSize(0));
  }

  @Test
  public void test_unbekannte_id_aendert_nichts() {
    Gleis g1 = this.steuerung.getGleise().first();
    this.abgleich.abgleichen(List.of());

    assertThrows(IllegalArgumentException.class,
      () -> this.abgleich.abgleichen(List.of(g1.getId().toString(), "gibtsnicht@test")));
    assertThat(g1.isBesetzt(), is(false));
  }

  @Test
  public void test_resource_unbekannte_id_400() {
    assertThrows(BadRequestException.class,
      () -> this.gleisResource.abgleichen(List.of("gibtsnicht@test")));
  }

  @Test
  public void test_resource_ok() {
    Response response = this.gleisResource.abgleichen(List.of());
    assertThat(response.getStatus(), is(200));
  }
}
