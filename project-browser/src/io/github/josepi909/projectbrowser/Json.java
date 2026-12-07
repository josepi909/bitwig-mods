package io.github.josepi909.projectbrowser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Just enough JSON for the library: write strings and numbers, read back objects (as Maps), arrays (as
 * Lists), strings, numbers (as Long or Double), true, false and null. Java has none of its own, and mods
 * can't share one.
 */
final class Json {
   private Json() {
   }

   /** The text as a JSON string, quotes included. */
   static String quote(String s) {
      if (s == null) {
         return "null";
      }
      StringBuilder b = new StringBuilder(s.length() + 2).append('"');
      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         switch (c) {
            case '"' -> b.append("\\\"");
            case '\\' -> b.append("\\\\");
            case '\n' -> b.append("\\n");
            case '\r' -> b.append("\\r");
            case '\t' -> b.append("\\t");
            default -> {
               if (c < 0x20) {
                  b.append(String.format("\\u%04x", (int) c));
               } else {
                  b.append(c);
               }
            }
         }
      }
      return b.append('"').toString();
   }

   /** The text read as JSON; throws IllegalArgumentException where it isn't. */
   static Object parse(String text) {
      Reader r = new Reader(text);
      r.space();
      Object value = r.value();
      r.space();
      if (r.at < text.length()) {
         throw r.error("text after the end");
      }
      return value;
   }

   private static final int MAX_DEPTH = 64;                  // objects in lists in objects: the library's has 4

   private static final class Reader {
      final String s;
      int at;
      int depth;                                                       // objects and lists open now

      Reader(String s) {
         this.s = s;
      }

      IllegalArgumentException error(String what) {
         return new IllegalArgumentException("JSON: " + what + " at " + at);
      }

      void space() {
         while (at < s.length() && Character.isWhitespace(s.charAt(at))) {
            at++;
         }
      }

      Object value() {
         if (at >= s.length()) {
            throw error("unexpected end");
         }
         char c = s.charAt(at);
         if (c == '{' || c == '[') {
            if (++depth > MAX_DEPTH) {
               throw error("nested too deeply");                       // a damaged file: refused, not a stack overflow
            }
            Object inside = c == '{' ? object() : array();
            depth--;
            return inside;
         } else if (c == '"') {
            return string();
         } else if (s.startsWith("true", at)) {
            at += 4;
            return Boolean.TRUE;
         } else if (s.startsWith("false", at)) {
            at += 5;
            return Boolean.FALSE;
         } else if (s.startsWith("null", at)) {
            at += 4;
            return null;
         }
         return number();
      }

      Map<String, Object> object() {
         Map<String, Object> m = new LinkedHashMap<>();
         at++;                                                          // {
         space();
         if (at < s.length() && s.charAt(at) == '}') {
            at++;
            return m;
         }
         while (true) {
            space();
            String key = string();
            space();
            if (at >= s.length() || s.charAt(at) != ':') {
               throw error("':' expected");
            }
            at++;
            space();
            m.put(key, value());
            space();
            if (at >= s.length()) {
               throw error("unexpected end");
            }
            char c = s.charAt(at++);
            if (c == '}') {
               return m;
            }
            if (c != ',') {
               throw error("',' or '}' expected");
            }
         }
      }

      List<Object> array() {
         List<Object> list = new ArrayList<>();
         at++;                                                          // [
         space();
         if (at < s.length() && s.charAt(at) == ']') {
            at++;
            return list;
         }
         while (true) {
            space();
            list.add(value());
            space();
            if (at >= s.length()) {
               throw error("unexpected end");
            }
            char c = s.charAt(at++);
            if (c == ']') {
               return list;
            }
            if (c != ',') {
               throw error("',' or ']' expected");
            }
         }
      }

      String string() {
         if (at >= s.length() || s.charAt(at) != '"') {
            throw error("'\"' expected");
         }
         at++;
         StringBuilder b = new StringBuilder();
         while (at < s.length()) {
            char c = s.charAt(at++);
            if (c == '"') {
               return b.toString();
            }
            if (c != '\\') {
               b.append(c);
               continue;
            }
            if (at >= s.length()) {
               break;
            }
            char e = s.charAt(at++);
            switch (e) {
               case 'n' -> b.append('\n');
               case 'r' -> b.append('\r');
               case 't' -> b.append('\t');
               case 'b' -> b.append('\b');
               case 'f' -> b.append('\f');
               case 'u' -> {
                  if (at + 4 > s.length()) {
                     throw error("short \\u");
                  }
                  b.append((char) Integer.parseInt(s.substring(at, at + 4), 16));
                  at += 4;
               }
               default -> b.append(e);                                // \" \\ \/
            }
         }
         throw error("unended string");
      }

      Object number() {
         int from = at;
         while (at < s.length() && "+-0123456789.eE".indexOf(s.charAt(at)) >= 0) {
            at++;
         }
         String n = s.substring(from, at);
         if (n.isEmpty()) {
            throw error("value expected");
         }
         try {
            if (n.indexOf('.') < 0 && n.indexOf('e') < 0 && n.indexOf('E') < 0) {
               return Long.valueOf(n);
            }
            return Double.valueOf(n);
         } catch (NumberFormatException e) {
            throw error("bad number " + n);
         }
      }
   }

   // ------------------------------------------------------------------ reading helpers

   static String str(Map<?, ?> m, String key) {
      Object v = m == null ? null : m.get(key);
      return v instanceof String s ? s : null;
   }

   static long num(Map<?, ?> m, String key) {
      Object v = m == null ? null : m.get(key);
      return v instanceof Number n ? n.longValue() : 0L;
   }

   static List<?> list(Map<?, ?> m, String key) {
      Object v = m == null ? null : m.get(key);
      return v instanceof List<?> l ? l : List.of();
   }
}
