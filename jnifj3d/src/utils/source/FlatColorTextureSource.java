package utils.source;

import java.util.HashMap;

import org.jogamp.java3d.ImageComponent2D;
import org.jogamp.java3d.Texture;
import org.jogamp.java3d.Texture2D;
import org.jogamp.java3d.TextureCubeMap;
import org.jogamp.java3d.TextureUnitState;

import javaawt.image.BufferedImage;

/**
 * examples from NiGeometryShader are:
 public static String		white			= "#FFFFFFFF";
 public static String		black			= "#FF000000";
 public static String		lighting		= "#FF00F040";
 public static String		reflectivity	= "#FF0A0A0A";
 public static String		gray			= "#FF808080s";
 public static String		magenta			= "#FFFF00FF";
 public static String		default_n		= "#FFFF8080";
 public static String		default_ns		= "#FFFF8080n";
 public static String		grayCube		= "#FF555555c";
 
 */
public class FlatColorTextureSource implements TextureSource {
	/**
	 * A hashmap of the loaded {@code Texture2D} instances.
	 *  NOT WEAK, don't load too many flat colors
	 */
	private static HashMap<String, Texture2D>			loadedTextures			= new HashMap<String, Texture2D>();
	private static HashMap<String, TextureUnitState>	loadedTextureUnitStates	= new HashMap<String, TextureUnitState>();

	/**
	 * @param bsas  
	 */
	public FlatColorTextureSource() {

	}

	@Override
	public boolean textureFileExists(String texName) {
		if (texName.startsWith("#") && texName.length() <= 10)
			return true;
		else
			return false;
	}

	@Override
	public Texture getTexture(String texName) {
		if (texName.startsWith("#") && texName.length() <= 10) {
			Texture tex = checkCachedTexture(texName);
			if (tex == null) {
				// default to just ARGB, but specials override
				int rgb = Integer.parseUnsignedInt(texName.substring(1, 9), 16);
				int textureFormat = Texture.RGBA;
				int bufferedImageFormat = BufferedImage.TYPE_INT_ARGB;
				int imageCompFormat = ImageComponent2D.FORMAT_RGBA;

				if (texName.endsWith("n")) {
					//means a normal texture (rg only?)
					rgb = rgb & 0x00FFFF00;
					textureFormat = Texture.RGB;
					bufferedImageFormat = BufferedImage.TYPE_INT_RGB;
					imageCompFormat = ImageComponent2D.FORMAT_RGB;
				} else if (texName.endsWith("s")) {
					//means a single channel color
					rgb = rgb & 0x00FF0000;
					textureFormat = Texture.RGB;
					bufferedImageFormat = BufferedImage.TYPE_INT_RGB;
					imageCompFormat = ImageComponent2D.FORMAT_RGB;
				}

				BufferedImage image = new BufferedImage(4, 4, bufferedImageFormat);
				for (int x = 0; x < 4; x++)
					for (int y = 0; y < 4; y++)
						image.setRGB(x, y, rgb);
				ImageComponent2D imageComp = new ImageComponent2D(imageCompFormat, image);

				if (texName.endsWith("c")) {
					// means a cube texture
					TextureCubeMap tcm = new TextureCubeMap(Texture.BASE_LEVEL, Texture.RGBA, image.getWidth());
					for (int f = 0; f < 6; f++)
						tcm.setImage(0, f, imageComp);
					tex = tcm;
				} else {
					tex = new Texture2D(Texture.BASE_LEVEL, textureFormat, 4, 4);
					tex.setImage(0, imageComp);
				}

			}
			return tex;
		} else {
			System.err.println(
					"FlatColorTextureSource must start with # and be 4 values and an optional letter, not " + texName);
			return null;
		}

	}

	@Override
	public TextureUnitState getTextureUnitState(String texName) {
		return getTextureUnitState(texName, false);
	}

	@Override
	public TextureUnitState getTextureUnitState(String texName, boolean dropMip0) {
		if (texName.startsWith("#") && texName.length() <= 10) {
			TextureUnitState texUS = checkCachedTextureUnitState(texName);
			if (texUS == null) {
				Texture tex = getTexture(texName);
				//notice nulls are fine
				TextureUnitState tus = new TextureUnitState();
				tus.setTexture(tex);
				tus.setName(texName);
				cacheTextureUnitState(texName, tus);
				texUS = tus;
			}
			return texUS;

		} else {
			System.err.println(
					"FlatColorTextureSource must start with # and be 4 values and an optional letter, not " + texName);
			return null;
		}
	}

	/**
	 * Called to early out in case of cache hit, very likely to return null! 
	 * @param filename
	 * @return Possibly a pre-loaded Texture, does not load if not found
	 */
	public static Texture checkCachedTexture(String filename) {
		return loadedTextures.get(filename);
	}

	/**
	 * 
	 * @param filename
	 * @return
	 */
	public static TextureUnitState checkCachedTextureUnitState(String filename) {
		return loadedTextureUnitStates.get(filename);
	}

	public static void cacheTexture(String filename, Texture2D tex) {
		loadedTextures.put(filename, tex);
	}

	public static void cacheTextureUnitState(String filename, TextureUnitState tus) {
		loadedTextureUnitStates.put(filename, tus);
	}

	/**
	 * For debug purposes, not necessary to call, should never be big and can never be the wrong color
	 */
	public static void clearCache() {
		loadedTextures.clear();
		loadedTextureUnitStates.clear();
	}

}
