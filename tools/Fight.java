import java.awt.*; import java.awt.geom.AffineTransform; import java.awt.image.BufferedImage; import java.io.File; import javax.imageio.ImageIO;
public class Fight { public static void main(String[] a) throws Exception { File d=new File(a[0]);
 BufferedImage o=new BufferedImage(1100,720,BufferedImage.TYPE_INT_RGB); Graphics2D g=o.createGraphics(); g.setColor(new Color(90,60,120)); g.fillRect(0,0,1100,720);
 BufferedImage isl=ImageIO.read(new File(d,"island_nopick.png")), pick=ImageIO.read(new File(d,"pick.png")), zh=ImageIO.read(new File(d,"zombie_hurt.png")), base=ImageIO.read(new File(d,"island_base.png")), zb=ImageIO.read(new File(d,"zombie.png"));
 g.drawImage(isl,0,0,null); g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,0.6f)); g.drawImage(zh,201,266,null); g.setComposite(AlphaComposite.SrcOver);
 AffineTransform t=new AffineTransform(); t.translate(106+16,253+77); t.rotate(Math.toRadians(82)); t.translate(-16,-77); g.drawImage(pick,t,null);
 g.translate(550,0); g.drawImage(base,0,0,null); AffineTransform z=new AffineTransform(); z.translate(201+102,266+236); z.rotate(Math.toRadians(50)); z.translate(-102,-236); g.drawImage(zb,z,null);
 ImageIO.write(o,"png",new File(a[1])); } }
