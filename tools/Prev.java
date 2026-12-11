import java.awt.*; import java.awt.image.BufferedImage; import java.io.File; import javax.imageio.ImageIO;
public class Prev { public static void main(String[] a) throws Exception {
 int w=1920,h=1080; float k=Math.max(h/1024f,w/2048f); BufferedImage o=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB); Graphics2D g=o.createGraphics();
 g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
 String[] n={"sky","mini_left","mini_right","island"}; float[][] p={{-512,0},{40,396},{850,280},{296,24}};
 for(int i=0;i<n.length;i++){ BufferedImage t=ImageIO.read(new File(a[0],n[i]+".png")); int x=Math.round(w/2f+(p[i][0]-512)*k), y=Math.round(h/2f+(p[i][1]-512)*k); g.drawImage(t,x,y,Math.round(t.getWidth()*k),Math.round(t.getHeight()*k),null);} 
 int by=Math.round(h/2f+(962-512)*k); g.setColor(new Color(255,240,200)); g.fillRect(w/2-260,by,520,10);
 ImageIO.write(o,"png",new File(a[1])); } }
