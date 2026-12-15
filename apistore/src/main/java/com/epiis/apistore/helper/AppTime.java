package com.epiis.apistore.helper;

import java.time.*;

public final class AppTime {
  private AppTime() {}

  public static LocalDateTime now() {
    return LocalDateTime.now(ZoneId.of("America/Lima"));
  }
}
