package com.hyrrapp.modules.jobs.store;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
@Component @RequiredArgsConstructor
public class JobSnapshotCodec {
 private final ObjectMapper mapper;
 public <T> T read(JsonNode node, Class<T> type) {
  ObjectNode normalized = mapper.createObjectNode();
  node.properties().forEach(e -> {
   String[] parts=e.getKey().split("_"); StringBuilder key=new StringBuilder(parts[0]);
   for(int i=1;i<parts.length;i++) key.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
   normalized.set(key.toString(),e.getValue());
  });
  return mapper.convertValue(normalized,type);
 }
 public ObjectNode root(JsonNode node) { return node instanceof ObjectNode o ? o.deepCopy() : mapper.createObjectNode(); }
 public JsonNode tree(Object value) { return mapper.valueToTree(value); }
}
