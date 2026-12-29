import java.lang.reflect.*; import java.util.*;
public class Abs { public static void main(String[] a) throws Exception { Class<?> c=Class.forName(a[0],false,Abs.class.getClassLoader()); for (Constructor<?> k: c.getDeclaredConstructors()) System.out.println(k);
 Set<String> seen=new HashSet<>(); List<Method> all=new ArrayList<>(); for (Class<?> t=c;t!=null;t=t.getSuperclass()) all.addAll(List.of(t.getDeclaredMethods())); all.addAll(List.of(c.getMethods()));
 Set<String> impl=new HashSet<>(); for (Method m: all) if(!Modifier.isAbstract(m.getModifiers())) impl.add(m.getName()+Arrays.toString(m.getParameterTypes()));
 for (Method m: all) { String k=m.getName()+Arrays.toString(m.getParameterTypes()); if(Modifier.isAbstract(m.getModifiers())&&!impl.contains(k)&&seen.add(k)) System.out.println(m); } } }
