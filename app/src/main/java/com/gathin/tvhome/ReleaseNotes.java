package com.gathin.tvhome;

import java.util.Locale;

final class ReleaseNotes {
    static final String EMPTY="No changelog was published for this release.";

    static String clean(String body){
        if(body==null)return EMPTY;
        StringBuilder out=new StringBuilder();
        boolean code=false;
        for(String raw:body.substring(0,Math.min(body.length(),24000)).split("\n")){
            String line=raw.trim();
            if(line.startsWith("~~~") || line.startsWith("```")){code=!code;continue;}
            if(code || line.isEmpty() || line.startsWith("<") || line.startsWith("!["))continue;
            boolean heading=line.startsWith("#");
            line=line.replaceFirst("^#+\\s*","").replace("**","").replace("__","").replace("`","");
            String key=line.toLowerCase(Locale.ROOT);
            if(heading && key.matches("(install(ation)?|verify|checksums?|downloads?|assets|screenshots?)(\\s.*)?"))break;
            if(heading && (key.startsWith("astra launcher ") || key.equals("what's new")
                    || key.equals("changelog") || key.matches("v?\\d+(\\.\\d+)+")))continue;
            line=line.replaceAll("\\[([^\\]]{1,160})\\]\\([^)]{1,1024}\\)","$1")
                    .replaceFirst("^[-*+]\\s+","• ").trim();
            if(line.isEmpty())continue;
            if(out.length()>0)out.append("\n\n");
            out.append(line);
            if(out.length()>6000)return out.substring(0,6000)+"…";
        }
        return out.length()==0?EMPTY:out.toString();
    }
}
