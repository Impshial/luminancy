import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Run java tools/WandHudSprite.java from the project root to rebuild the HUD atlas. */
public final class WandHudSprite {
  // 112x24 empty wand, then a six-pixel strip of lit crystal for the channel.
  static final BufferedImage sheet = new BufferedImage(112, 54, BufferedImage.TYPE_INT_ARGB);
  static final String keys = ".#abcdeghijklmnpqrstuvwx";
  static final int[] colors = {
    0, 0x180e1a, 0x37201e, 0x61351b, 0x955824, 0xc88c32, 0xf2c253, 0xffe690, 0xfff7c3,
    0x180d23, 0x271138, 0x39184e, 0x47205a, 0x301244, 0x481b6b, 0x652892, 0x8132bd,
    0x9844e7, 0xb865fc, 0xcb85ff, 0xe0b4ff, 0xf9e6ff, 0x78442a, 0x482623
  };

  static void row(int x, int y, String pixels) {
    for (int i = 0; i < pixels.length(); i++) {
      int c = keys.indexOf(pixels.charAt(i));
      if (c > 0) sheet.setRGB(x + i, y, 0xff000000 | colors[c]);
    }
  }

  public static void main(String[] args) throws Exception {
    String[] shaft = {"#", "c", "w", "i", "k", "l", "k", "j", "j", "i", "x", "b", "a", "#"};
    for (int y = 0; y < shaft.length; y++) row(9, y + 5, shaft[y].repeat(77));
    for (int i : new int[]{13, 31, 50, 73}) {
      row(i, 6, "ccddccc");
      row(i + 4, 7, "cccc");
      row(i - 1, 16, "www");
    }
    String[] handle = {
      ".....#####.", "....#ceeed#", "....#eghge#", ".####eggee#", "#cdeegeddd#",
      "#degggeddc#", "#eggeeedcc#", "#deeeeedcc#", "#ddedddccc#", "#ddddcdccc#",
      "#cddcccccb#", "#bccbccbcb#", ".####bcccc#", "....#cdddc#", "....#bcddb#", ".....#####."
    };
    for (int y = 0; y < handle.length; y++) row(0, y + 4, handle[y]);
    String[] fork = {
      ".......#############","......#cdeeeeeeeeedd#",".....#degghgggggggec#",
      ".....#egeeeeeeeeeddb#","..####ggedccbbbbbbb#","..#ceeggeeb########",
      ".#deggggeeb#",".#egheeedb#",".#egeeddb#",".#deeedc######",
      ".#degedcdegeedb#",".#ddgedcegggeec#"
    };
    for (int i = 0; i < fork.length; i++) {
      row(82, i, fork[i]);
      row(82, 23 - i, fork[i].replace('h','e').replace('g','d').replace('e','d').replace('d','c'));
    }
    row(84, 12, "deedccdeeddb");
    row(84, 13, "deedbcddccbb");
    row(84, 14, "deddcb");
    row(84, 15, "deedcc");
    row(84, 16, "cdddedcc");
    row(88, 19, "cddeeedddcccc");
    row(89, 20, "deeeggeeeeed");
    row(89, 21, "cdddeeeedddc");
    String[] crystal = {
      "....#########","...#psstttuuv#","..#psstuuuutvs#",".#prsstttttutsq#",
      "#qrsstttttttusrp#","#stuuuuuuvvvvutts#","#qrrsssssssttsrq#",
      ".#pqqrrrrrrtsrq#","..#npqqqqqqsrr#","...#nnppppprq#","....#########"
    };
    for (int i = 0; i < crystal.length; i++) row(94, 6 + i, crystal[i]);
    for (int y = 0; y < 6; y++) row(0, 24 + y, "rsttsq".substring(y, y + 1).repeat(72));
    // Same silhouette, for a brief lavender highlight on a confirmed gain.
    for (int y = 0; y < 24; y++)
      for (int x = 0; x < 112; x++)
        if (sheet.getRGB(x, y) != 0) sheet.setRGB(x, 30 + y, 0xffdf95ff);
    File file = new File("src/main/resources/assets/luminancy/textures/gui/wand_gauge.png");
    file.getParentFile().mkdirs();
    ImageIO.write(sheet, "png", file);
  }
}
