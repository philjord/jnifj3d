package nif.shader;

import java.util.ArrayList;

import org.jogamp.vecmath.Color3f;
import org.jogamp.vecmath.Color4f;
import org.jogamp.vecmath.Vector2f;

import nif.basic.NifRef;
import nif.compound.NifColor3;
import nif.compound.NifColor4;
import nif.enums.BSLightingShaderType;
import nif.enums.ShaderFlags1;
import nif.enums.ShaderFlags2;
import nif.enums.TexClampMode;
import nif.j3d.NiToJ3dData;
import nif.niobject.NiObject;
import nif.niobject.NiProperty;
import nif.niobject.bgsm.BSMaterial;
import nif.niobject.bgsm.BSMaterialDataBGEM;
import nif.niobject.bgsm.BSMaterialDataBGSM;
import nif.niobject.bs.BSEffectShaderProperty;
import nif.niobject.bs.BSLightingShaderProperty;
import nif.niobject.bs.BSShaderProperty;
import nif.niobject.bs.BSShaderTextureSet;
import utils.source.MaterialsSource;

public class PropertyList extends ArrayList<NiObject> {

	private NiToJ3dData niToJ3dData;

	public PropertyList(NifRef[] properties, NiToJ3dData niToJ3dData) {
		this.niToJ3dData = niToJ3dData;
		if (properties != null) {
			for (int i = 0; i < properties.length; i++) {
				NiObject prop = niToJ3dData.get(properties[i]);
				if (prop != null) {
					add(prop);
				}
			}
		}
	}

	/** 
	 * Used by setupProgramFO3 and also the condition eval from shader prog testing
	 * @return
	 */
	public BSLightingShaderProperty getBSLightingShaderProperty() {
		for (NiObject p : this) {
			if (p instanceof BSLightingShaderProperty)
				return (BSLightingShaderProperty)p;
		}
		return null;
	}

	/** 
	 * Used by setupProgramFO3 and for the single NiAlphaProperty call in setupProgramCE1
	 * @return
	 */
	public NiProperty get(Class<? extends NiProperty> type) {
		for (NiObject p : this) {
			if (type.isInstance(p))
				return (NiProperty)p;
		}
		return null;
	}

	/** 
	 * Used by setupProgramCE1 only
	 * @return
	 */
	public BSLightingShaderProperty2 getBSLightingShaderProperty2() {
		for (NiObject p : this) {
			if (p instanceof BSLightingShaderProperty)
				return new BSLightingShaderProperty2((BSLightingShaderProperty)p, niToJ3dData);
		}
		return null;
	}

	/** 
	 * Used by setupProgramCE1 only
	 * @return
	 */
	public BSEffectShaderProperty2 getBSEffectShaderProperty2() {
		for (NiObject p : this) {
			if (p instanceof BSEffectShaderProperty)
				return new BSEffectShaderProperty2((BSEffectShaderProperty)p);
		}
		return null;
	}

	/**
	 * This class extends the BSLightingShaderProperty and BSEffectShaderProperty
	 * To match the mucking around done in 
	 * https://github.com/fo76utils/nifskope/blob/develop/src/gl/glproperty.cpp#L1394
	 * 
	 * That puts new methods into the classes of the  loaded nif format file to make them
	 * merge the newer materials overrides into the shaderproperty loaded from the file
	 * C++ has this garbage "multiple file" thing for classes where extra methods can appear
	 * elsewhere, which is total bollocks, so I'll just have to wrap the base class and expose
	 * any of the base class members when required
	 * So we've got it here for use by the NiGeometryAppearance
	 */

	static class BSShaderLightingProperty2 {

		protected BSMaterial			material;
		protected BSLightingShaderType	shaderType;												// note around FO76 there is a confusion where this can be  ShaderType155
		protected ShaderFlags1			shaderFlags1;
		protected ShaderFlags2			shaderFlags2;

		public BSShaderProperty			iSPData;

		public boolean					hasVertexColors			= false;
		public boolean					hasVertexAlpha			= false;

		public boolean					depthTest				= false;
		public boolean					depthWrite				= false;
		public boolean					isDoubleSided			= false;
		public boolean					isVertexAlphaAnimation	= false;
		public int						bsVersion				= 0;							// the file loaded source data

		public Vector2f					uvScale					= new Vector2f(1.0f, 1.0f);
		public Vector2f					uvOffset				= new Vector2f(1.0f, 1.0f);
		public TexClampMode				clampMode				= TexClampMode.CLAMP_S_CLAMP_T;
		public float					environmentReflection	= 0.0f;

		public boolean					hasEnvironmentMap		= false;
		public boolean					greyscaleColor			= false;

		BSShaderTextureSet				iTextureSet				= null;

		public BSShaderLightingProperty2(BSShaderProperty bSShaderProperty, NiToJ3dData niToJ3dData) {
			updateImpl(bSShaderProperty, niToJ3dData);
		}

		//https://github.com/fo76utils/nifskope/blob/develop/src/gl/glproperty.cpp#L817
		void updateImpl(BSShaderProperty bSShaderProperty, NiToJ3dData niToJ3dData) {
			this.iSPData = bSShaderProperty;
			bsVersion = iSPData.nVer.BS_Version;
			material = getMaterial();

			if (bsVersion >= 170) {
				// Starfield
				//TODO: not used yet, see setupProgramCE2 setSFMaterial(name);
			} else if (bsVersion >= 83) {
				// Skyrim, Fallout 4, Fallout 76

				if (iSPData instanceof BSLightingShaderProperty) {
					BSLightingShaderProperty lsp = (BSLightingShaderProperty)iSPData;
					if (lsp.TextureSet != null && lsp.TextureSet.ref != -1) {
						iTextureSet = (BSShaderTextureSet)niToJ3dData.get(lsp.TextureSet);
					}
				}
			} else {
				// Fallout 3/New Vegas
				//NOT used in this system, see the older setupProgramFO3 code in the NiGeometryAppearanceChader class
			}

		}

		public BSMaterial getMaterial() {
			if (material != null)
				return material;

			if (iSPData instanceof BSLightingShaderProperty) {
				BSLightingShaderProperty lsp = (BSLightingShaderProperty)iSPData;
				if (lsp.name.toLowerCase().endsWith(".bgsm")) {
					return MaterialsSource.bgsmSource.getShaderMaterial(lsp.name);
				}
				return null;
			} else {
				BSEffectShaderProperty esp = (BSEffectShaderProperty)iSPData;
				if (esp.name.toLowerCase().endsWith(".bgem")) {
					try {
						return MaterialsSource.bgsmSource.getEffectMaterial(esp.name);
					} catch (ClassCastException e) {
						//ClassCastException: class nif.niobject.bgsm.ShaderMaterial cannot be cast to class nif.niobject.bgsm.EffectMaterial 
						// extracting shapes from Furniture\ProtectronPod\ProtectronPod01.nif
						System.out.println("badness trying to get an EffectMaterial called " + esp.name);
						e.printStackTrace();
					}
				}
				return null;
			}
		}
		/*
				//Need to understand this weird append and crc business
				void BSShaderLightingProperty::setFlags1( const NifModel * nif )
				{
					if ( bsVersion >= 151 ) {
						auto sf1 = nif->getArray<quint32>( iSPData, "SF1" );
						auto sf2 = nif->getArray<quint32>( iSPData, "SF2" );
						sf1.append( sf2 );
				
						uint64_t flags = 0;
						for ( auto sf : sf1 ) {
							flags |= ShaderFlags::CRC_TO_FLAG.value( sf, 0 );
						}
						flags1 = ShaderFlags::SF1( (uint32_t)flags );
					} else {
						flags1 = ShaderFlags::SF1( nif->get<unsigned int>(iSPData, "Shader Flags 1") );
					}
				}
				
				void BSShaderLightingProperty::setFlags2( const NifModel * nif )
				{
					if ( bsVersion >= 151 ) {
						auto sf1 = nif->getArray<quint32>( iSPData, "SF1" );
						auto sf2 = nif->getArray<quint32>( iSPData, "SF2" );
						sf1.append( sf2 );
				
						uint64_t flags = 0;
						for ( auto sf : sf1 ) {
							flags |= ShaderFlags::CRC_TO_FLAG.value( sf, 0 );
						}
						flags2 = ShaderFlags::SF2( (uint32_t)(flags >> 32) );
					} else {
						flags2 = ShaderFlags::SF2( nif->get<unsigned int>(iSPData, "Shader Flags 2") );
					}
				}
			*/

		boolean hasSF1(int bit) {
			return ShaderFlags1.isBitSet(shaderFlags1, bit);
		}

		boolean hasSF2(int bit) {
			return ShaderFlags2.isBitSet(shaderFlags2, bit);
		}

		boolean isST(BSLightingShaderType type) {
			return type == shaderType;
		}

		//TODO: not used?
		/*	private HashMap<String, Integer> hash;
			int getId(String id) {
				if (hash == null) {
					hash = new HashMap<String, Integer>();
					hash.put("base", 0);
					hash.put("dark", 1);
					hash.put("detail", 2);
					hash.put("gloss", 3);
					hash.put("glow", 4);
					hash.put("bumpmap", 5);
					hash.put("decal0", 6);
					hash.put("decal1", 7);
				}
				Integer i = hash.get(id);
				return i == null ? -1 : i;
			}*/

		public static int //
		BGSM1_DIFFUSE = 0, //
				BGSM1_NORMAL = 1, //
				BGSM1_SPECULAR = 2, //
				BGSM1_G2P = 3, //
				BGSM1_ENV = 4, //
				BGSM20_GLOW = 4, //
				BGSM1_GLOW = 5, //
				BGSM1_ENVMASK = 5, //
				BGSM20_REFLECT = 6, //
				BGSM20_LIGHTING = 7, //

				BGSM1_MAX = 9, //
				BGSM20_MAX = 10;//

		public String fileName(int id) {

			// Starfield (not implemented here)
			if (bsVersion >= 170) {
				System.err.println("Starfield (not implemented here)");
				return "";
			}

			// Fallout 4 or 76 BGSM file
			if (bsVersion >= 130 && material != null && material instanceof BSMaterialDataBGSM) {
				// BSLSP
				BSMaterialDataBGSM m = (BSMaterialDataBGSM)(material);
				if (true) {//m.isValid() ) {
					String[] tex = m.textureList;
					if (tex.length >= BGSM1_MAX) {
						switch (id) {
							case 0: // Diffuse
								if (!tex[BGSM1_DIFFUSE].isEmpty())
									return tex[BGSM1_DIFFUSE];
								break;
							case 1: // Normal
								if (!tex[BGSM1_NORMAL].isEmpty())
									return tex[BGSM1_NORMAL];
								break;
							case 2: // Glow
								if (tex.length == BGSM1_MAX && m.bGlowmap != 0 && !tex[BGSM1_GLOW].isEmpty())
									return tex[BGSM1_GLOW];

								if (tex.length == BGSM20_MAX && m.bGlowmap != 0 && !tex[BGSM20_GLOW].isEmpty())
									return tex[BGSM20_GLOW];
								break;
							case 3: // Greyscale
								if (m.bGrayscaleToPaletteColor != 0 && !tex[BGSM1_G2P].isEmpty())
									return tex[BGSM1_G2P];
								break;
							case 4: // Cubemap
								if (tex.length == BGSM1_MAX && m.bEnvironmentMapping != 0 && !tex[BGSM1_ENV].isEmpty())
									return tex[BGSM1_ENV];
								break;
							case 5: // Env Mask
								if (m.bEnvironmentMapping != 0 && !tex[BGSM1_ENVMASK].isEmpty())
									return tex[BGSM1_ENVMASK];
								break;
							case 7: // Specular
								if (m.bSpecularEnabled != 0 && !tex[BGSM1_SPECULAR].isEmpty())
									return tex[BGSM1_SPECULAR];
								break;
						}
					}
					if (tex.length >= BGSM20_MAX) {
						switch (id) {
							case 8:
								if (m.bSpecularEnabled != 0 && !tex[BGSM20_REFLECT].isEmpty())
									return tex[BGSM20_REFLECT];
								break;
							case 9:
								if (m.bSpecularEnabled != 0 && !tex[BGSM20_LIGHTING].isEmpty())
									return tex[BGSM20_LIGHTING];
								break;
						}
					}
				}

				if (bsVersion < 151)
					return "";
			} else if (bsVersion >= 130 && material != null && material instanceof BSMaterialDataBGEM) {
				// From Fallout 4 or 76 effect material file
				BSMaterialDataBGEM m = (BSMaterialDataBGEM)(material);
				if (true) {//m.isValid() ) {
					String[] tex = m.textureList;
					if (id == 6 || id == 7)
						id--;
					return tex[id];
				}

				return "";
			}

			// From iTextureSet			
			if (iTextureSet != null) {
				if (bsVersion >= 151 && (id == 8 || id == 9))
					id++;
				if (id >= 0 && id < iTextureSet.numTextures) {
					return iTextureSet.textures[id];
				}

				return "";
			}
			// I don't see the bslsp.TextureArrays anywhere here??
			/* if (bslsp.TextureSet != null && bslsp.TextureSet.ref != -1) {
					BSShaderTextureSet texSet = (BSShaderTextureSet)niToJ3dData.get(bslsp.TextureSet);
					return texSet.textures[textureSlot];
				} else if (bslsp.TextureArrays != null && bslsp.TextureArrays.length > textureSlot) {
					// these can be up to 175 "wide" I'm gonna use the first one for fun
					return bslsp.TextureArrays[textureSlot].TextureArray[0];
				}*/

			// Handle niobject name="BSEffectShaderProperty...	 
			if (iSPData instanceof BSEffectShaderProperty) {
				BSEffectShaderProperty esp = (BSEffectShaderProperty)iSPData;

				switch (id) {
					case 0:
						return esp.SourceTexture;
					case 1:
						return esp.GreyscaleTexture;
					case 2:
						return esp.EnvMapTexture;
					case 3:
						return esp.NormalTexture;
					case 4:
						return esp.EnvMaskTexture;
					case 6:
						return esp.ReflectanceTexture;
					case 7:
						return esp.LightingTexture;
				}
			}

			return "";
		}

	}

	static class BSLightingShaderProperty2 extends BSShaderLightingProperty2 {

		public boolean	hasGlowMap				= false;
		public boolean	hasEmittance			= false;
		public boolean	hasSoftlight			= false;
		public boolean	hasBacklight			= false;
		public boolean	hasRimlight				= false;
		public boolean	hasSpecularMap			= false;
		public boolean	hasMultiLayerParallax	= false;
		public boolean	useEnvironmentMask		= false;
		public boolean	hasHeightMap			= false;
		public boolean	hasRefraction			= false;
		public boolean	hasDetailMask			= false;
		public boolean	hasTintMask				= false;
		public boolean	hasTintColor			= false;
		public Color3f	emissiveColor			= new Color3f(0, 0, 0);
		public float	emissiveMult			= 1.0f;
		public Color3f	specularColor			= new Color3f(0, 0, 0);
		public float	specularGloss			= 0;
		public float	specularStrength		= 0;
		public Color3f	tintColor				= new Color3f(0, 0, 0);
		public float	alpha					= 1.0f;
		public float	lightingEffect1			= 0.0f;
		public float	lightingEffect2			= 1.0f;

		// Multi-layer properties
		public float	innerThickness			= 1.0f;
		//public boolean innerTextureScale.reset();
		public float	outerRefractionStrength	= 0.0f;
		public float	outerReflectionStrength	= 1.0f;
		public Vector2f	innerTextureScale		= new Vector2f(1.0f, 1.0f);

		public float	fresnelPower			= 5.0f;
		public float	paletteScale			= 1.0f;
		public float	rimPower				= 2.0f;
		public float	backlightPower			= 0.0f;

		public BSLightingShaderProperty2(BSLightingShaderProperty bSLightingShaderProperty, NiToJ3dData niToJ3dData) {
			super(bSLightingShaderProperty, niToJ3dData);
			updateParams();
		}

		//https://github.com/fo76utils/nifskope/blob/develop/src/gl/glproperty.cpp#L1349			
		void updateParams() {

			if (bsVersion >= 170) {
				System.err.println("lsp.nVer.BS_Version >= 170");
				return;
			}
			//TODO: some FO76 might have a ShaderType155 here instead!
			shaderType = (BSLightingShaderType)((BSLightingShaderProperty)iSPData).ShaderType;

			// check vs this there is a setFlags and it's got some code in it
			//https://github.com/fo76utils/nifskope/blob/develop/src/gl/glproperty.cpp#L1251
			shaderFlags1 = ((BSLightingShaderProperty)iSPData).ShaderFlags1;
			shaderFlags2 = ((BSLightingShaderProperty)iSPData).ShaderFlags2;

			if (bsVersion >= 151) {
				shaderType = BSLightingShaderType.ST_EnvironmentMap;
				hasVertexAlpha = true;
				hasVertexColors = true;
			} else {
				shaderType = (BSLightingShaderType)iSPData.ShaderType;
				hasVertexAlpha = hasSF1(ShaderFlags1.SLSF1_Vertex_Alpha);
				hasVertexColors = hasSF2(ShaderFlags2.SLSF2_Vertex_Colors);
			}
			isVertexAlphaAnimation = hasSF2(ShaderFlags2.SLSF2_Tree_Anim);

			BSMaterialDataBGSM m = (BSMaterialDataBGSM)getMaterial();
			if (m != null) {
				alpha = m.fAlpha;

				uvScale.set(m.fUScale, m.fVScale);
				uvOffset.set(m.fUOffset, m.fVOffset);

				specularColor = Color3f(m.cSpecularColor);
				specularGloss = m.fSmoothness;
				specularStrength = m.fSpecularMult;

				emissiveColor = Color3f(m.cEmittanceColor);
				emissiveMult = m.fEmittanceMult;

				if (m.bTileU && m.bTileV)
					clampMode = TexClampMode.WRAP_S_WRAP_T;
				else if (m.bTileU)
					clampMode = TexClampMode.WRAP_S_CLAMP_T;
				else if (m.bTileV)
					clampMode = TexClampMode.CLAMP_S_WRAP_T;
				else
					clampMode = TexClampMode.CLAMP_S_CLAMP_T;

				fresnelPower = m.fFresnelPower;
				greyscaleColor = m.bGrayscaleToPaletteColor != 0;
				paletteScale = m.fGrayscaleToPaletteScale;

				hasSpecularMap = m.bSpecularEnabled != 0
									&& (!m.textureList[2].isEmpty()
										|| (iSPData.nVer.BS_Version >= 151 && !m.textureList[7].isEmpty()));
				hasGlowMap = m.bGlowmap != 0;
				hasEmittance = m.bEmitEnabled != 0;
				hasBacklight = m.bBackLighting != 0;
				hasRimlight = m.bRimLighting != 0;
				hasSoftlight = m.bSubsurfaceLighting != 0;
				rimPower = m.fRimPower;
				backlightPower = m.fBacklightPower;
				isDoubleSided = m.bTwoSided != 0;
				depthTest = m.bZBufferTest != 0;
				depthWrite = m.bZBufferWrite != 0;

				hasEnvironmentMap = m.bEnvironmentMapping != 0 || m.bPBR != 0;
				useEnvironmentMask = hasEnvironmentMap && !(m.bGlowmap != 0) && !m.textureList[5].isEmpty();
				environmentReflection = m.fEnvironmentMappingMaskScale;

				if (hasSoftlight)
					lightingEffect1 = m.fSubsurfaceLightingRolloff;

				isVertexAlphaAnimation = m.bTree != 0;

			} else { // m == nullptr

				BSLightingShaderProperty lsp = (BSLightingShaderProperty)iSPData;

				isDoubleSided = hasSF2(ShaderFlags2.SLSF2_Double_Sided);
				depthTest = hasSF1(ShaderFlags1.SLSF1_ZBuffer_Test);
				depthWrite = hasSF2(ShaderFlags2.SLSF2_ZBuffer_Write);

				alpha = lsp.Alpha;

				uvScale.set(lsp.UVScale.u, lsp.UVScale.v);
				uvOffset.set(lsp.UVOffSet.u, lsp.UVOffSet.v);
				clampMode = lsp.TextureClampMode;

				// Specular
				if (hasSF1(ShaderFlags1.SLSF1_Specular)) {
					specularColor.set(lsp.SpecularColor.r, lsp.SpecularColor.g, lsp.SpecularColor.b);
					specularGloss = lsp.Glossiness;
					if (specularGloss == 0.0f) // FO4
						specularGloss = lsp.Smoothness;
					specularStrength = lsp.SpecularStrength;
				}

				// Emissive
				emissiveColor.set(lsp.EmissiveColor.r, lsp.EmissiveColor.g, lsp.EmissiveColor.b);
				emissiveMult = lsp.EmissiveMultiple;

				hasEmittance = hasSF1(ShaderFlags1.SLSF1_Own_Emit);
				hasGlowMap = isST(BSLightingShaderType.ST_GlowShader)	&& hasSF2(ShaderFlags2.SLSF2_Glow_Map)
								&& !fileName(2).isEmpty();

				// Version Dependent settings
				if (bsVersion < 130) {
					lightingEffect1 = lsp.LightingEffect1;
					lightingEffect2 = lsp.LightingEffect2;

					innerThickness = lsp.ParallaxInnerLayerThickness;
					outerRefractionStrength = lsp.ParallaxRefractionScale;
					outerReflectionStrength = lsp.ParallaxEnvmapStrength;
					if (lsp.ParallaxInnerLayerTextureScale != null)
						innerTextureScale.set(lsp.ParallaxInnerLayerTextureScale.u,
								lsp.ParallaxInnerLayerTextureScale.v);

					hasSpecularMap = hasSF1(ShaderFlags1.SLSF1_Specular) && !fileName(7).isEmpty();
					hasHeightMap = isST(BSLightingShaderType.ST_Heightmap)	&& hasSF1(ShaderFlags1.SLSF1_Parallax)
									&& !fileName(3).isEmpty();
					hasBacklight = hasSF2(ShaderFlags2.SLSF2_Back_Lighting);
					hasRimlight = hasSF2(ShaderFlags2.SLSF2_Rim_Lighting);
					hasSoftlight = hasSF2(ShaderFlags2.SLSF2_Soft_Lighting);
					hasMultiLayerParallax = hasSF2(ShaderFlags2.SLSF2_Multi_Layer_Parallax);
					hasRefraction = hasSF1(ShaderFlags1.SLSF1_Refraction);

					hasTintMask = isST(BSLightingShaderType.ST_Facegen);
					hasDetailMask = hasTintMask;

					if (isST(BSLightingShaderType.ST_HairTint))
						setTintColor(lsp.HairTintColor);
					else if (isST(BSLightingShaderType.ST_SkinTint))
						setTintColor(lsp.SkinTintColor);
				} else {
					hasSpecularMap = hasSF1(ShaderFlags1.SLSF1_Specular);
					greyscaleColor = hasSF1(ShaderFlags1.SLSF1_Greyscale_To_PaletteColor);
					paletteScale = lsp.GrayscaletoPaletteScale;
					lightingEffect1 = lsp.SubsurfaceRolloff;
					backlightPower = lsp.BacklightPower;
					fresnelPower = lsp.FresnelPower;
				}

				// Environment Map, Mask and Reflection Scale
				hasEnvironmentMap = (isST(BSLightingShaderType.ST_EnvironmentMap)
										&& hasSF1(ShaderFlags1.SLSF1_Environment_Mapping))
									|| (isST(BSLightingShaderType.ST_EyeEnvmap)
										&& hasSF1(ShaderFlags1.SLSF1_Eye_Environment_Mapping))
									|| (lsp.nVer.BS_Version == 100 && hasMultiLayerParallax);

				useEnvironmentMask = hasEnvironmentMap && !fileName(5).isEmpty();

				if (isST(BSLightingShaderType.ST_EnvironmentMap))
					environmentReflection = lsp.EnvironmentMapScale;
				else if (isST(BSLightingShaderType.ST_EyeEnvmap))
					environmentReflection = lsp.EyeCubemapScale;
			}
		}

		//https://github.com/fo76utils/nifskope/blob/develop/src/gl/glproperty.cpp#L1511
		private void setTintColor(NifColor3 hairTintColor) {
			hasTintColor = true;
			tintColor = Color3f(hairTintColor);
		}

	}

	static class BSEffectShaderProperty2 extends BSShaderLightingProperty2 {

		public boolean	hasSourceTexture	= false;
		public boolean	hasGreyscaleMap		= false;

		public boolean	hasNormalMap		= false;
		public boolean	hasEnvironmentMask	= false;
		public boolean	useFalloff			= false;
		public boolean	hasRGBFalloff		= false;

		public boolean	greyscaleAlpha		= false;

		public boolean	hasWeaponBlood		= false;

		static class Falloff {
			float	startAngle		= 1.0f;
			float	stopAngle		= 0.0f;

			float	startOpacity	= 1.0f;
			float	stopOpacity		= 0.0f;

			float	softDepth		= 1.0f;
		}

		public Falloff	falloff				= new Falloff();

		public float	lumEmittance		= 0.0f;

		public Color4f	emissiveColor		= new Color4f(0, 0, 0, 0);
		public float	emissiveMult		= 1.0f;
		public float	lightingInfluence	= 0.0f;

		public BSEffectShaderProperty2(BSEffectShaderProperty bSEffectShaderProperty) {
			super(bSEffectShaderProperty, null);
			updateParams();
		}

		//https://github.com/fo76utils/nifskope/blob/develop/src/gl/glproperty.cpp#L1567
		void updateParams() {

			//TODO: some FO76 might have a ShaderType155 here instead!
			shaderType = (BSLightingShaderType)((BSEffectShaderProperty)iSPData).ShaderType;
			// possibly the setFlags method does useful stuff
			shaderFlags1 = ((BSEffectShaderProperty)iSPData).ShaderFlags1;
			shaderFlags2 = ((BSEffectShaderProperty)iSPData).ShaderFlags2;

			hasVertexAlpha = hasSF1(ShaderFlags1.SLSF1_Vertex_Alpha);
			hasVertexColors = hasSF2(ShaderFlags2.SLSF2_Vertex_Colors);
			isVertexAlphaAnimation = hasSF2(ShaderFlags2.SLSF2_Tree_Anim);

			BSMaterialDataBGEM m = (BSMaterialDataBGEM)getMaterial();
			if (m != null) {
				hasSourceTexture = !m.textureList[0].isEmpty();
				hasGreyscaleMap = !m.textureList[1].isEmpty();
				hasEnvironmentMap = !m.textureList[2].isEmpty();
				hasNormalMap = !m.textureList[3].isEmpty();
				hasEnvironmentMask = !m.textureList[4].isEmpty();

				environmentReflection = m.fEnvironmentMappingMaskScale;

				greyscaleAlpha = m.bGrayscaleToPaletteAlpha != 0;
				greyscaleColor = m.bGrayscaleToPaletteColor != 0;
				useFalloff = m.bFalloffEnabled != 0;
				hasRGBFalloff = m.bFalloffColorEnabled != 0;

				depthTest = m.bZBufferTest != 0;
				depthWrite = m.bZBufferWrite != 0;
				isDoubleSided = m.bTwoSided != 0;

				lumEmittance = m.fLumEmittance;

				uvScale.set(m.fUScale, m.fVScale);
				uvOffset.set(m.fUOffset, m.fVOffset);

				if (m.bTileU && m.bTileV)
					clampMode = TexClampMode.WRAP_S_WRAP_T;
				else if (m.bTileU)
					clampMode = TexClampMode.WRAP_S_CLAMP_T;
				else if (m.bTileV)
					clampMode = TexClampMode.CLAMP_S_WRAP_T;
				else
					clampMode = TexClampMode.CLAMP_S_CLAMP_T;

				emissiveColor = Color4f(m.cBaseColor, m.fAlpha);
				emissiveMult = m.fBaseColorScale;

				if (m.bEffectLightingEnabled != 0)
					lightingInfluence = m.fLightingInfluence;

				falloff.startAngle = m.fFalloffStartAngle;
				falloff.stopAngle = m.fFalloffStopAngle;
				falloff.startOpacity = m.fFalloffStartOpacity;
				falloff.stopOpacity = m.fFalloffStopOpacity;
				falloff.softDepth = m.fSoftDepth;

			} else { // m == nullptr

				BSEffectShaderProperty esp = (BSEffectShaderProperty)iSPData;

				hasSourceTexture = !esp.SourceTexture.isEmpty();
				hasGreyscaleMap = !esp.GreyscaleTexture.isEmpty();

				greyscaleAlpha = hasSF1(ShaderFlags1.SLSF1_Greyscale_To_PaletteAlpha);
				greyscaleColor = hasSF1(ShaderFlags1.SLSF1_Greyscale_To_PaletteColor);
				useFalloff = hasSF1(ShaderFlags1.SLSF1_Use_Falloff);

				depthTest = hasSF1(ShaderFlags1.SLSF1_ZBuffer_Test);
				depthWrite = hasSF2(ShaderFlags2.SLSF2_ZBuffer_Write);
				isDoubleSided = hasSF2(ShaderFlags2.SLSF2_Double_Sided);

				if (esp.nVer.BS_Version < 130) {
					hasWeaponBlood = hasSF2(ShaderFlags2.SLSF2_Weapon_Blood);
				} else {
					hasEnvironmentMap = !esp.EnvMapTexture.isEmpty();
					hasEnvironmentMask = !esp.EnvMaskTexture.isEmpty();
					hasNormalMap = !esp.NormalTexture.isEmpty();

					environmentReflection = esp.EnvironmentMapScale;

					// Receive Shadows = RGB Falloff for FO4
					hasRGBFalloff = hasSF1(8);//(1 << 8)); slightly diff bitmask system
				}

				uvScale.set(esp.UVScale.u, esp.UVScale.v);
				uvOffset.set(esp.UVOffSet.u, esp.UVOffSet.v);
				clampMode = esp.TextureClampMode;

				emissiveColor = Color4f(esp.BaseColor);
				emissiveMult = esp.BaseColorScale;

				if (hasSF2(ShaderFlags2.SLSF2_Effect_Lighting))
					lightingInfluence = esp.LightingInfluence / 255.0f;

				falloff.startAngle = esp.FalloffStartAngle;
				falloff.stopAngle = esp.FalloffStopAngle;
				falloff.startOpacity = esp.FalloffStartOpacity;
				falloff.stopOpacity = esp.FalloffStopOpacity;
				falloff.softDepth = esp.SoftFalloffDepth;
			}
		}

		
		public float getAlpha() {
			return emissiveColor.w;
		}

	}

	

	private static Color3f Color3f(NifColor3 c) {
		if (c != null)
			return new Color3f(c.r, c.g, c.b);
		else
			return new Color3f();
	}

	private static Color4f Color4f(NifColor3 c, float a) {
		return new Color4f(c.r, c.g, c.b, a);
	}
	
	private static Color4f Color4f(NifColor4 c) {
		return new Color4f(c.r, c.g, c.b, c.a);
	}
}
