import java.nio.file.*; import java.util.*; import java.util.jar.*; import java.net.*; import java.io.*;
import org.objectweb.asm.*; import org.objectweb.asm.commons.*; import com.google.gson.*;
import org.geysermc.conduit.Value; import org.geysermc.hydraulic.entity.layer.*; import org.geysermc.hydraulic.entity.*;
public class LayerCheck {
  static JsonElement norm(JsonElement e){ if(e.isJsonObject()){var o=new TreeMap<String,JsonElement>(); e.getAsJsonObject().entrySet().forEach(x->o.put(x.getKey(),norm(x.getValue()))); var r=new JsonObject(); o.forEach(r::add); return r;}
    if(e.isJsonArray()){ List<JsonElement> l=new ArrayList<>(); e.getAsJsonArray().forEach(x->l.add(norm(x))); if(!l.isEmpty()&&l.getFirst().isJsonObject()&&l.getFirst().getAsJsonObject().has("name")) l.sort(Comparator.comparing(x->x.getAsJsonObject().get("name").getAsString())); var a=new JsonArray(); l.forEach(a::add); return a;}
    if(e.isJsonPrimitive()&&e.getAsJsonPrimitive().isNumber()) return new JsonPrimitive(Math.round(e.getAsDouble()*1e4)/1e4); return e; }
  public static void main(String[] a) throws Exception {
    Path out = Path.of(a[1]); Files.deleteIfExists(out);
    try (JarFile in = new JarFile(a[0]); JarOutputStream o = new JarOutputStream(Files.newOutputStream(out))) {
      for (JarEntry e : Collections.list(in.entries())) { String n = e.getName(); if (!n.startsWith("net/minecraft/client/model/")||n.startsWith("net/minecraft/client/model/geom/")||!n.endsWith(".class")) continue;
        ClassWriter w = new ClassWriter(0); new ClassReader(in.getInputStream(e).readAllBytes()).accept(new ClassRemapper(w, new Remapper(Opcodes.ASM9){ public String map(String t){ return t.startsWith("net/minecraft/client/model/")&&!t.startsWith("net/minecraft/client/model/geom/")? t.replace("net/minecraft/client/model/","copied/model/"):t; }}),0);
        o.putNextEntry(new JarEntry(n.replace("net/minecraft/client/model/","copied/model/"))); o.write(w.toByteArray()); } }
    JsonObject layers = JsonParser.parseString(Files.readString(Path.of(a[2]))).getAsJsonObject().getAsJsonObject("layers");
    var loader = new URLClassLoader(new URL[]{out.toUri().toURL()}, null); LayerBuilder b = new LayerBuilder(loader); int ok=0,bad=0,skipped=0;
    for (String key : layers.keySet()) { String call = key.substring(0,key.indexOf('(')), args = key.substring(key.indexOf('(')+1,key.length()-1);
      String owner = call.substring(0,call.lastIndexOf('.')).replace("net/minecraft/client/model/","copied/model/"), m = call.substring(call.lastIndexOf('.')+1);
      if (!args.isEmpty()) { skipped++; continue; }
      try { JsonElement got = norm(new Gson().toJsonTree(b.build(new Value.StaticCall(owner,m,List.of())).build("minecraft",key,null)));
        if (got.equals(norm(layers.get(key)))) ok++; else { bad++; System.out.println("DIFF "+key+"\n "+got.toString().substring(0,300)+"\n "+norm(layers.get(key)).toString().substring(0,300)); } }
      catch (NoSuchMethodException e) { skipped++; } catch (UnsupportedOperationException e) { if (String.valueOf(e.getMessage()).startsWith("Not a layer")) skipped++; else { bad++; System.out.println("FAIL "+key+" "+e+" "+e.getCause()); } }
      catch (Throwable e) { bad++; System.out.println("FAIL "+key+" "+e); e.printStackTrace(System.out);} }
    System.out.println("ok "+ok+" bad "+bad+" skipped "+skipped); System.exit(0);
  } }
