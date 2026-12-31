package org.json;
public class JSONObject {
 final java.util.Map<String,Object> vals=new java.util.HashMap<>();
 public JSONObject(){}
 public JSONObject(String ignored){throw new UnsupportedOperationException();}
 public JSONObject put(String k,Object v){vals.put(k,v);return this;}
 public String optString(String k){return vals.getOrDefault(k,"").toString();}
 public boolean optBoolean(String k,boolean fallback){return vals.get(k) instanceof Boolean b?b:fallback;}
 public long optLong(String k,long fallback){return vals.get(k) instanceof Number n?n.longValue():fallback;}
 public JSONArray getJSONArray(String k){return (JSONArray)vals.get(k);}
 public JSONArray optJSONArray(String k){return vals.get(k) instanceof JSONArray j?j:null;}

 private static String quote(String s){
  StringBuilder out=new StringBuilder("\"");
  for(char c:s.toCharArray()){
   switch(c){case '\\' -> out.append("\\\\");case '"' -> out.append("\\\"");case '\n' -> out.append("\\n");case '\r' -> out.append("\\r");case '\t' -> out.append("\\t");default -> {if(c<32)out.append(String.format("\\u%04x",(int)c));else out.append(c);}}
  }
  return out.append('"').toString();
 }
 public String toString(){
  var values=new java.util.StringJoiner(",","{","}");
  for(var e:vals.entrySet()){
   Object v=e.getValue();
   values.add(quote(e.getKey())+":"+(v==null?"null":v instanceof Number||v instanceof Boolean?v.toString():quote(v.toString())));
  }
  return values.toString();
 }
}
