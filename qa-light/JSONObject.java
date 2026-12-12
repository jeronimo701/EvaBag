package org.json;
public class JSONObject {
 final java.util.Map<String,Object> vals=new java.util.HashMap<>();
 public JSONObject(){}
 public JSONObject(String ignored){throw new UnsupportedOperationException();}
 public JSONObject put(String k,Object v){vals.put(k,v);return this;}
 public String optString(String k){return vals.getOrDefault(k,"").toString();}
 public boolean optBoolean(String k,boolean fallback){return vals.get(k) instanceof Boolean b?b:fallback;}
 public long optLong(String k,long fallback){return vals.get(k) instanceof Number n?n.longValue():fallback;}
 public JSONArray optJSONArray(String k){return vals.get(k) instanceof JSONArray j?j:null;}
}