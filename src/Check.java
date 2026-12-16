package dev.wakecode.alarm;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import org.json.*;

final class Check {
    static final String USER="letscrackit01";
    static JSONObject fetch() throws Exception {
        String query="{activeDailyCodingChallengeQuestion{date question{title titleSlug}} "
            +"recentAcSubmissionList(username:\""+USER+"\",limit:20){titleSlug timestamp}}";
        HttpURLConnection conn=(HttpURLConnection)new URL("https://leetcode.com/graphql/").openConnection();
        try {
            conn.setConnectTimeout(9000);
            conn.setReadTimeout(10000);
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type","application/json");
            conn.setRequestProperty("Referer","https://leetcode.com/");
            conn.setUseCaches(false);
            conn.setDoOutput(true);
            try(OutputStream out=conn.getOutputStream()){
                out.write(new JSONObject().put("query",query).toString().getBytes(StandardCharsets.UTF_8));
            }
            StringBuilder result=new StringBuilder();
            try(BufferedReader in=new BufferedReader(new InputStreamReader(conn.getInputStream(),StandardCharsets.UTF_8))){
                String line;
                while((line=in.readLine())!=null) result.append(line);
            }
            return new JSONObject(result.toString()).getJSONObject("data");
        } finally {conn.disconnect();}
    }
    static JSONObject daily(JSONObject data) throws Exception {
        JSONObject d=data.getJSONObject("activeDailyCodingChallengeQuestion");
        if(!LocalDate.now(ZoneOffset.UTC).toString().equals(d.getString("date"))) throw new IOException("Stale daily");
        return d.getJSONObject("question");
    }
    static boolean accepted(JSONObject data,String slug,long start) throws Exception {
        JSONArray list=data.getJSONArray("recentAcSubmissionList");
        for(int i=0;i<list.length();i++){
            JSONObject a=list.getJSONObject(i);
            if(slug.equals(a.getString("titleSlug")) && a.getLong("timestamp")>start) return true;
        }
        return false;
    }
}
