package com.epiis.apistore.generic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class ResponseGenericTest {

  @Test
  void success() {
    var response = ResponseGeneric.ok("test");

    assertEquals("success", response.type());
    assertEquals("test", response.data());
  }

  @Test
  void warning() {
    var response = ResponseGeneric.warning("Stock insuficiente");

    assertEquals("warning", response.type());
    assertEquals(List.of("Stock insuficiente"), response.listMessage());
    assertNull(response.data());
  }
}
