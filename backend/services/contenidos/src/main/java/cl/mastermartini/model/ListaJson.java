package cl.mastermartini.model;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.ArrayList;
import java.util.List;

/** Guarda listas cortas (pasos, ingredientes, ids de productos) como JSON en una columna TEXT. */
public final class ListaJson {
  private static final ObjectMapper MAPPER = new ObjectMapper();

  private ListaJson() {}

  private static String escribir(Object lista) {
    try {
      return MAPPER.writeValueAsString(lista == null ? List.of() : lista);
    } catch (Exception e) {
      throw new IllegalArgumentException(e);
    }
  }

  private static <T> List<T> leer(String json, TypeReference<List<T>> tipo) {
    if (json == null || json.isBlank()) return new ArrayList<>();
    try {
      return new ArrayList<>(MAPPER.readValue(json, tipo));
    } catch (Exception e) {
      throw new IllegalArgumentException(e);
    }
  }

  @Converter
  public static class Textos implements AttributeConverter<List<String>, String> {
    public String convertToDatabaseColumn(List<String> v) { return escribir(v); }
    public List<String> convertToEntityAttribute(String v) { return leer(v, new TypeReference<>() {}); }
  }

  @Converter
  public static class Ids implements AttributeConverter<List<Long>, String> {
    public String convertToDatabaseColumn(List<Long> v) { return escribir(v); }
    public List<Long> convertToEntityAttribute(String v) { return leer(v, new TypeReference<>() {}); }
  }
}
