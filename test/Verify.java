package dev.wakecode.alarm;
import org.json.*;
public class Verify {
    public static void main(String[] args) throws Exception {
        JSONObject data=Check.fetch();
        String slug=Check.daily(data).getString("titleSlug");
        System.out.println(slug);
        JSONObject row=data.getJSONArray("recentAcSubmissionList").getJSONObject(0);
        String problem=row.getString("titleSlug");
        long time=row.getLong("timestamp");
        if(Check.accepted(data,problem,time)||Check.accepted(data,"impossible",0)
           ||!Check.accepted(data,problem,time-1)||Check.accepted(data,slug,System.currentTimeMillis()/1000)) throw new AssertionError();
        System.out.println("Passed matching, wrong problem, previous acceptance and cutoff checks");
    }
}
