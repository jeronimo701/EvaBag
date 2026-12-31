package org.json;
public class JSONArray {
 final java.util.List<JSONObject> a=new java.util.ArrayList<>();
 public JSONArray(){}
 public JSONArray(String ignored){throw new UnsupportedOperationException();}
 public JSONArray put(JSONObject o){a.add(o);return this;}
 public int length(){return a.size();}
 public JSONObject getJSONObject(int i){return a.get(i);}
 public JSONObject optJSONObject(int i){return a.get(i);}
}