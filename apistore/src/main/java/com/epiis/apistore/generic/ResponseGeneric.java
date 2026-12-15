package com.epiis.apistore.generic;

public record ResponseGeneric<T>(String type, java.util.List<String> listMessage, T data) {
  public static <T> ResponseGeneric<T> ok(T data) {
    return new ResponseGeneric<>("success", java.util.List.of(), data);
  }

  public static ResponseGeneric<Void> warning(String message) {
    return new ResponseGeneric<>("warning", java.util.List.of(message), null);
  }
}
