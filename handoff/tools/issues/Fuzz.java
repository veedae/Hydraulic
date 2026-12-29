import javax.imageio.ImageIO; import java.awt.image.*; import java.io.*; import java.util.*; import java.util.zip.CRC32;
public class Fuzz { public static void main(String[] a) throws Exception {
 Map<String,Integer> seen=new TreeMap<>(); Random r=new Random(1); ImageIO.setUseCache(false);
 int[] types={BufferedImage.TYPE_INT_ARGB,BufferedImage.TYPE_BYTE_INDEXED,BufferedImage.TYPE_BYTE_GRAY};
 for(int t:types){ BufferedImage im=new BufferedImage(16,16,t); for(int i=0;i<16;i++)im.setRGB(i,i,0xff00ff00+i*7); ByteArrayOutputStream o=new ByteArrayOutputStream(); ImageIO.write(im,"png",o); byte[] b=o.toByteArray();
  for(int n=0;n<25000;n++){ byte[] c=b.clone(); int k=1+r.nextInt(2); for(int j=0;j<k;j++){int p=8+r.nextInt(c.length-8); if(p>=16&&p<24&&(p%4)!=3)continue; c[p]=(byte)r.nextInt(256);} 
   if(n%5==0) c=Arrays.copyOf(c, 8+r.nextInt(c.length-8));
   try{ImageIO.read(new ByteArrayInputStream(c));}catch(IOException e){}catch(Throwable e){ if(seen.merge(e.toString(),1,Integer::sum)==1) System.out.println(e+" "+e.getStackTrace()[0]+" "+HexFormat.of().formatHex(c)); } } }
 System.out.println("done");seen.forEach((k,v)->System.out.println(v+" "+k)); } }
