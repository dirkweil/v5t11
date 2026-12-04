package de.gedoplan.v5t11.leitstand.entity.fahrstrasse;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

public class FahrstrasseTest {

  private static String shortName(String name) {
    Fahrstrasse fahrstrasse = new Fahrstrasse();
    fahrstrasse.setName(name);
    return fahrstrasse.getShortName();
  }

  @Test
  public void test_shortName() {
    assertEquals("9a-105-8a", shortName("9a-W1+W2-105-W4-8a"));
    assertEquals("1004-1007-1009", shortName("1004-W1006+1007+W1008-1009"));
    assertEquals("1001-1002", shortName("1001-W1003-1002"));
    assertEquals("1011-NBf.102", shortName("1011-NBf.102"));
    assertEquals("W3", shortName("W3"));
  }
}
