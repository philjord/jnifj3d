#version 410

precision mediump float;

// best location is th shaders folder in nifskope so I can debug both
// found here locally C:\temp\NifSkope\shaders
// online code for NifSkope 2.0 Dev11 here:
//https://github.com/fo76utils/nifskope/blob/develop/res/shaders/fo4_default.frag

uniform mat4 glModelMatrix;
uniform mat4 glModelViewMatrixInverse;


uniform sampler2D BaseMap;
uniform sampler2D NormalMap;
uniform sampler2D GlowMap;
uniform sampler2D BacklightMap;
uniform sampler2D SpecularMap;
uniform sampler2D GreyscaleMap;
uniform sampler2D EnvironmentMap;
uniform samplerCube CubeMap;

uniform vec3 specColor;
uniform float specStrength;
uniform float specGlossiness; // "Smoothness" in FO4; 0-1
uniform float fresnelPower;

uniform float paletteScale;

uniform vec3 glowColor;
uniform float glowMult;

uniform float alpha;
//A bit altered, not important
uniform int alphaTestEnabled;
uniform int alphaTestFunction;
uniform float alphaTestValue;
//uniform int alphaFlags;			// bits 0 to 2: alpha test mode, bit 3: alpha blending enabled
//uniform float alphaThreshold;



uniform vec3 tintColor;

//these 2 are mat4 textureTransform in .vert
//uniform vec2 uvScale;
//uniform vec2 uvOffset;

uniform bool hasEmit;
uniform bool hasGlowMap;
uniform bool hasSoftlight;
uniform bool hasBacklight;
uniform bool hasRimlight;
uniform bool hasTintColor;
uniform bool hasCubeMap;
uniform bool hasEnvMask;
uniform bool hasSpecularMap;
uniform bool greyscaleColor;

uniform float subsurfaceRolloff;
uniform float rimPower;
uniform float backlightPower;

uniform float envReflection;

in vec3 LightDir;
in vec3 ViewDir;//in vec3 ViewVec;//umm.. what?

in vec2 glTexCoord0; //in vec2 texCoord;

flat in vec4 A;
in vec4 C;
flat in vec4 D;

in mat3 btnMatrix;
flat in mat3 reflMatrix;

out vec4 fragColor; 



vec3 ViewDir_norm = normalize( ViewDir );
mat3 btnMatrix_norm = mat3( normalize( btnMatrix[0] ), normalize( btnMatrix[1] ), normalize( btnMatrix[2] ) );

#ifndef M_PI
	#define M_PI 3.1415926535897932384626433832795
#endif

#define FLT_EPSILON 1.192092896e-07F // smallest such that 1.0 + FLT_EPSILON != 1.0






float OrenNayar( vec3 L, vec3 V, vec3 N, float roughness, float NdotL )
{
	//float NdotL = dot(N, L);
	float NdotV = dot(N, V);
	float LdotV = dot(L, V);

	float rough2 = roughness * roughness;

	float A = 1.0 - 0.5 * (rough2 / (rough2 + 0.57));
	float B = 0.45 * (rough2 / (rough2 + 0.09));

	float a = min( NdotV, NdotL );
	float b = max( NdotV, NdotL );
	b = (sign(b) == 0.0) ? FLT_EPSILON : sign(b) * max( 0.01, abs(b) ); // For fudging the smoothness of C
	float C = sqrt( (1.0 - a * a) * (1.0 - b * b) ) / b;

	float gamma = LdotV - NdotL * NdotV;
	float L1 = A + B * max( gamma, FLT_EPSILON ) * C;

	return L1 * max( NdotL, FLT_EPSILON );
}

float OrenNayarFull(float NdotL, float NdotV, float LdotV, float roughness)
{
	float	NdotL0 = clamp(NdotL, FLT_EPSILON, 1.0);
	float	angleVN = acos(clamp(abs(NdotV), FLT_EPSILON, 1.0));
	float	angleLN = acos(NdotL0);

	float	alpha = max(angleVN, angleLN);
	float	beta = min(angleVN, angleLN);
	float	gamma = (LdotV - NdotL * NdotV) / sqrt(max((1.0 - NdotL * NdotL) * (1.0 - NdotV * NdotV), 0.000025));

	float roughnessSquared = roughness * roughness;
	float roughnessSquared9 = (roughnessSquared / (roughnessSquared + 0.09));

	// C1, C2, and C3
	float C1 = 1.0 - 0.5 * (roughnessSquared / (roughnessSquared + 0.33));
	float C2 = 0.45 * roughnessSquared9;

	if( gamma >= 0.0 ) {
		C2 *= sin(alpha);
	} else {
		C2 *= (sin(alpha) - pow((2.0 * beta) / M_PI, 3.0));
	}

	float powValue = (4.0 * alpha * beta) / (M_PI * M_PI);
	float C3 = 0.125 * roughnessSquared9 * powValue * powValue;

	// Avoid asymptote at pi/2
	float asym = M_PI / 2.0;
	float lim1 = asym + 0.005;
	float lim2 = asym - 0.005;

	float ab2 = (alpha + beta) / 2.0;

	if ( beta >= asym && beta < lim1 )
		beta = lim1;
	else if ( beta < asym && beta >= lim2 )
		beta = lim2;

	if ( ab2 >= asym && ab2 < lim1 )
		ab2 = lim1;
	else if ( ab2 < asym && ab2 >= lim2 )
		ab2 = lim2;

	// Reflection
	float A = gamma * C2 * tan(beta);
	float B = (1.0 - abs(gamma)) * C3 * tan(ab2);

	float L1 = NdotL0 * (C1 + A + B);

	// Interreflection
	float twoBetaPi = 2.0 * beta / M_PI;
	float L2 = 0.17 * NdotL0 * (roughnessSquared / (roughnessSquared + 0.13)) * (1.0 - gamma * twoBetaPi * twoBetaPi);

	return L1 + L2;
}

// Schlick's Fresnel approximation
float fresnelSchlick( float VdotH, float F0 )
{
	float base = 1.0 - VdotH;
	float exp = pow( base, fresnelPower );
	return clamp( exp + F0 * (1.0 - exp), 0.0, 1.0 );
}

// The Torrance-Sparrow visibility factor, G
float VisibDiv( float NdotL, float NdotV, float VdotH, float NdotH )
{
	float denom = max( VdotH, FLT_EPSILON );
	float numL = min( NdotV, NdotL );
	float numR = 2.0 * NdotH;
	if ( denom >= (numL * numR) ) {
		numL = (numL == NdotV) ? 1.0 : (NdotL / NdotV);
		return (numL * numR) / denom;
	}
	return 1.0 / NdotV;
}

// this is a normalized Phong model used in the Torrance-Sparrow model
vec3 TorranceSparrow(float NdotL, float NdotH, float NdotV, float VdotH, vec3 color, float power, float F0)
{
	// D: Normalized phong model
	float D = ((power + 2.0) / (2.0 * M_PI)) * pow( NdotH, power );

	// G: Torrance-Sparrow visibility term divided by NdotV
	float G_NdotV = VisibDiv( NdotL, NdotV, VdotH, NdotH );

	// F: Schlick's approximation
	float F = fresnelSchlick( VdotH, F0 );

	// Torrance-Sparrow:
	// (F * G * D) / (4 * NdotL * NdotV)
	// Division by NdotV is done in VisibDiv()
	// and division by NdotL is removed since
	// outgoing radiance is determined by:
	// BRDF * NdotL * L()
	float spec = (F * G_NdotV * D) / 4.0;

	return color * spec * M_PI;
}

vec3 tonemap(vec3 x)
{
	float a = 0.15;
	float b = 0.50;
	float c = 0.10;
	float d = 0.20;
	float e = 0.02;
	float f = 0.30;

	vec3 z = x * x * D.a * (A.a * 4.22978723);
	z = (z * (a * z + b * c) + d * e) / (z * (a * z + b) + d * f) - e / f;
	return sqrt(z / (A.a * 0.93333333));
}


void main()
{
	vec2 offset = glTexCoord0.st; //vec2 offset = texCoord.st * uvScale + uvOffset;

	vec4 baseMap = texture( BaseMap, offset );

	vec4 color = vec4( baseMap.rgb, 1.0 );
	
	if(alphaTestEnabled != 0) {	
		float combinedA = baseMap.a * C.a;
		if(alphaTestFunction==512)discard;//never (never keep it)
		else if(alphaTestFunction==513 && !(combinedA < alphaTestValue))discard;
		else if(alphaTestFunction==514 && !(combinedA == alphaTestValue))discard;
		else if(alphaTestFunction==515 && !(combinedA <= alphaTestValue))discard;				
		else if(alphaTestFunction==516 && !(combinedA > alphaTestValue))discard;
		else if(alphaTestFunction==517 && !(combinedA != alphaTestValue))discard;
		else if(alphaTestFunction==518 && !(combinedA >= alphaTestValue))discard;			
		//alphaTestFunction==519//always (always keep it)
	}
	//if ( alphaFlags > 0 ) {
	//	float	a = C.a * baseMap.a * alpha;
	//	// 0: always, 1: <, 2: ==, 3: <=, 4: >, 5: !=, 6: >=, 7: never
	//	int	m = ( a < alphaThreshold ? 0x2B2B : ( a > alphaThreshold ? 0x7171 : 0x4D4D ) );
	//	if ( ( m & ( 1 << alphaFlags ) ) == 0 )
	//		discard;
	//	if ( ( alphaFlags & 8 ) != 0 )
	//		color.a = a;
	//}

	vec4 normalMap = texture( NormalMap, offset );					fragColor = normalMap ;return;
	vec4 specMap = texture( SpecularMap, offset );
	vec4 glowMap = texture( GlowMap, offset );

	vec3 normal = normalMap.rgb * 2.0 - 1.0;
	// Calculate missing blue channel
	normal.b = sqrt(max(1.0 - dot(normal.rg, normal.rg), 0.0));
	normal = normalize( btnMatrix_norm * normal );
	if ( !gl_FrontFacing )
		normal *= -1.0;

	vec3 L = normalize(LightDir);
	vec3 V = ViewDir_norm;
	vec3 R = reflect(-V, normal);
	vec3 H = normalize( L + V );

	float NdotL = dot(normal, L);
	float NdotL0 = max( NdotL, FLT_EPSILON );
	float NdotH = max( dot(normal, H), FLT_EPSILON );
	float NdotV = max( dot(normal, V), FLT_EPSILON );
	float VdotH = max( dot(V, H), FLT_EPSILON );
	float NdotNegL = max( dot(normal, -L), FLT_EPSILON );

	vec3 reflectedWS = reflMatrix * R;

	vec3 albedo = baseMap.rgb * C.rgb;
	vec3 diffuse = A.rgb + D.rgb * NdotL0;
	if ( greyscaleColor )
		albedo = textureLod( GreyscaleMap, vec2( baseMap.g, paletteScale * C.r ), 0.0 ).rgb;

	// Emissive
	vec3 emissive = vec3(0.0);
	if ( hasEmit ) {
		emissive += glowColor * glowMult;

		if ( hasGlowMap ) {
			emissive *= glowMap.rgb;
		}
	}

	// Specular
	float g = 1.0;
	float s = 1.0;
	float smoothness = clamp( specGlossiness, 0.0, 1.0 );
	float specMask = 1.0;
	vec3 spec = vec3(0.0);
	if ( hasSpecularMap ) {
		g = specMap.g;
		s = specMap.r;
		smoothness = g * smoothness;
		float fSpecularPower = exp2( smoothness * 10 + 1 );
		specMask = s * specStrength;

		spec = TorranceSparrow( NdotL0, NdotH, NdotV, VdotH, vec3(specMask), fSpecularPower, 0.2 ) * NdotL0 * D.rgb * specColor;
	}

	// Environment
	vec4 cube = textureLod( CubeMap, reflectedWS, 8.0 - smoothness * 8.0 );
	vec4 env = texture( EnvironmentMap, offset );
	if ( hasCubeMap ) {
		cube.rgb *= envReflection * specStrength;
		if ( hasEnvMask ) {
			cube.rgb *= env.r;
		} else {
			cube.rgb *= s;
		}

		spec += cube.rgb * diffuse;
	}

	vec3 backlight = vec3(0.0);
	if ( backlightPower > 0.0 ) {
		backlight = albedo * NdotNegL * clamp( backlightPower, 0.0, 1.0 );

		emissive += backlight * D.rgb;
	}

	vec3 rim = vec3(0.0);
	if ( hasRimlight ) {
		rim = vec3(pow((1.0 - NdotV), rimPower));
		rim *= smoothstep( -0.2, 1.0, dot(-L, V) );

		//emissive += rim * D.rgb * specMask;
	}

	// Diffuse
	float diff = OrenNayarFull( NdotL, dot(normal, V), dot(L, V), 1.0 - smoothness );
	diffuse = vec3(diff);

	vec3 soft = vec3(0.0);
	float wrap = NdotL;
	if ( hasSoftlight || subsurfaceRolloff > 0.0 ) {
		wrap = (wrap + subsurfaceRolloff) / (1.0 + subsurfaceRolloff);
		soft = albedo * max( 0.0, wrap ) * smoothstep( 1.0, 0.0, sqrt(diff) );

		diffuse += soft;
	}

	if ( hasTintColor ) {
		albedo *= tintColor;
	}

	// Diffuse
	color.rgb = diffuse * albedo * D.rgb;
	// Ambient
	color.rgb += A.rgb * albedo;
	// Specular
	color.rgb += spec;
	color.rgb += A.rgb * specMask * fresnelSchlick( VdotH, 0.2 ) * (1.0 - NdotV) * D.rgb;
	// Emissive
	float glowScaleSRGB = 1.0; //TODO: glowScaleSRGB in uniforms.glsl
	color.rgb += emissive * glowScaleSRGB;

	color.rgb = tonemap( color.rgb );

	fragColor = color;
}

/*
float G1V(float NdotV, float k)
{
    return 1.0 / (NdotV * (1.0 - k) + k);
}

float LightingFuncGGX_REF(float NdotL, float NdotV, float NdotH, float LdotH, float roughness, float F0)
{
    float alpha = roughness * roughness;
	
    float F;
    float D;
    float vis;

    // D
    float alphaSqr = alpha * alpha;
    float denom = NdotH * NdotH * (alphaSqr - 1.0) + 1.0;
    D = alphaSqr / (denom * denom);

    // F
    float LdotH5 = pow( 1.0 - LdotH, fresnelPower );
    F = F0 + (1.0 - F0) * LdotH5;

    // V
    float k = alpha / 2.0;
    vis = G1V( NdotL, k ) * G1V( NdotV, k );

    float specular = NdotL * D * F * vis;
    return specular;
}

vec3 tonemap(vec3 x)
{
	float _A = 0.15;
	float _B = 0.50;
	float _C = 0.10;
	float _D = 0.20;
	float _E = 0.02;
	float _F = 0.30;

	return ((x*(_A*x+_C*_B)+_D*_E)/(x*(_A*x+_B)+_D*_F))-_E/_F;
}

vec3 toGrayscale(vec3 color)
{
	return vec3(dot(vec3(0.3, 0.59, 0.11), color));
}

vec4 colorLookup( float x, float y ) 
{	
	//BTDX store these as BGRA so deswizzle to RGBA - PJ no?
	return  texture2D( GreyscaleMap, vec2( clamp(x, 0.0, 1.0), clamp(y, 0.0, 1.0)) );//.bgra;
}

float scale( float f, float min, float max )
{
	return f * ( max - min ) + min;
}

//float FLT_EPSILON = 1.192092896e-07F; // smallest such that 1.0 + FLT_EPSILON != 1.0
float FLT_EPSILON = 0.00001192092896; // cos gles no like it

void main( void )
{

																																			
	vec2 offset = glTexCoord0.st; 

	vec4 baseMap = texture2D( BaseMap, offset );								//gl_FragColor = baseMap;return;		

	if(alphaTestEnabled != 0) {	
		float combinedA = baseMap.a * C.a;
		if(alphaTestFunction==512)discard;//never (never keep it)
		else if(alphaTestFunction==513 && !(combinedA < alphaTestValue))discard;
		else if(alphaTestFunction==514 && !(combinedA == alphaTestValue))discard;
		else if(alphaTestFunction==515 && !(combinedA <= alphaTestValue))discard;				
		else if(alphaTestFunction==516 && !(combinedA > alphaTestValue))discard;
		else if(alphaTestFunction==517 && !(combinedA != alphaTestValue))discard;
		else if(alphaTestFunction==518 && !(combinedA >= alphaTestValue))discard;			
		//alphaTestFunction==519//always (always keep it)
	}
	
	
	//FIXME: PJ, this seems to cause big lighting trouble? it's cause teh sharp shadow lines
	//NOTE the my coords are y up whereas nifskope has z up
	vec4 normalMap = vec4( texture2D( NormalMap, offset ).xyy * 2.0 - 1.0, 0.0); //normalMap.y=0.0;
	//re-create the z  
	normalMap.z = sqrt( 1.0 - dot( normalMap.xy, normalMap.xy) );    								
																										//gl_FragColor =  normalMap;return;
	// spec only use 2 value r and g below (r is gloss, g is spec)
	//https://www.reddit.com/r/FalloutMods/comments/3uaq1l/fo4_lets_talk_about_texture_creation_editing/
	vec2 specMap = texture2D( SpecularMap, offset ).rg; 											//gl_FragColor =  vec4(specMap,0,1);return;
	 
	vec3 normal = normalize(normalMap.rgb * 2.0 - 1.0);											//gl_FragColor =  vec4(normal,1);return;
	if ( !gl_FrontFacing && bool(doubleSided) ) {
		normal *= -1.0;	
	}																							//gl_FragColor =  vec4(normal,1);return;
	
	vec3 L = normalize(LightDir);																//if(normal.x<0.9){gl_FragColor =  vec4(L,1);return;}
	vec3 V = normalize(ViewDir);		//normalize(ViewVec);																	//if(normal.x<0.9){gl_FragColor =  vec4(V,1);return;}
	vec3 R = reflect(-L, normal);																//gl_FragColor =  vec4(R,1);return;
	vec3 H = normalize( L + V );																	//gl_FragColor =  vec4(H,1);return;
	
	float NdotL = max( dot(normal, L), FLT_EPSILON );
	float NdotH = max( dot(normal, H), FLT_EPSILON );
	float NdotV = max( dot(normal, V), FLT_EPSILON );
	float LdotH = max( dot(L, H), FLT_EPSILON );
	float NdotNegL = max( dot(normal, -L), FLT_EPSILON );

	vec4 color;
	vec3 albedo = baseMap.rgb * C.rgb;										//gl_FragColor =  vec4(albedo,1);return;
	
	vec3 diffuse = A.rgb + (D.rgb * NdotL);									//gl_FragColor =  vec4(diffuse,1);return;
	
	if ( bool(greyscaleColor)) {
		vec4 luG = colorLookup( baseMap.g, C.g * paletteScale );
		albedo = luG.rgb;													//if(albedo.r > 0.2){gl_FragColor =  vec4(albedo,1);return;}//signal!
	}
	
	// Emissive
	vec3 emissive = vec3(0.0);
	if ( bool(hasEmit) ) {
		emissive += glowColor * glowMult;									//if(emissive.r > 0.2){gl_FragColor =  vec4(emissive,1);return;}//signal!
	}

	// Specular
	float g = 1.0;
	float s = 1.0;
	float roughness = 0.1;
	vec3 spec = vec3(0.0);
	if ( bool(hasSpecularMap) ) {
		g = specMap.r;
		s = specMap.g;
		roughness = scale( 1.0 - ( g * specGlossiness ), 0.1, 0.9 );
		spec = specColor * s * LightingFuncGGX_REF( NdotL, NdotV, NdotH, LdotH, roughness, 0.04 ) * specStrength;
		spec *= D.rgb * 0.9;
		spec = clamp( spec, 0.0, 1.0 );										//gl_FragColor =  vec4(spec,1);return;
	}
	
	// Environment
	// TODO: why does textureCube not work on Android? check again is does seem to
	
	//FIXME: I notice sk_env also has same problem, possibly all cubes are bum
	// note carefully that bsa display does not show all problems
	// notice I'm runnig hasEnvMask and it seems to work now
	vec3 reflected = reflect( V, normal );
	vec3 reflectedVS = b * reflected.x + t * reflected.y + N * reflected.z;
	vec3 reflectedWS = vec3( glModelMatrix * (glModelViewMatrixInverse * vec4( reflectedVS, 0.0 )) );

	//FIXEM: can't get the textureCube() to return a value
	if ( bool(hasCubeMap) ) {												//gl_FragColor =  vec4(0,1,1,1);return;//signal!
		// gles doesn't have this in the frag shader 
		//vec4 cube = textureCubeLod( CubeMap, reflectedWS, 8.0 - g * 8.0 );			//gl_FragColor =  vec4(cube.rgb,1);return;
		vec4 cube = textureCube( CubeMap, reflectedWS );				
		
	
		cube.rgb *= envReflection * specStrength * sqrt(g) * 0.9;
			
		//disabled because sk_env had trouble with this
		//vec4 env = texture2D( EnvironmentMap, offset );		
		//cube.rgb *= mix( s, env.r, float(hasEnvMask) );							
    
    	//FIXME:
    	// my dds cube appear to be black, and etc appear to just have one channel.
    	//Cube CubeMap texunit 3 file=FO4:Shared\Cubemaps\MetalBrushed02Cube_e.dds dds v ktx
    	float lum = (cube.r+cube.g+cube.b) / 24.0;// /3.0 is too bright! g must be too high
		albedo += vec3(lum,lum,lum);//cube.rgb;
		//albedo += cube.rgb;
	}


	vec3 backlight = vec3(0.0);
	if ( bool(hasBacklight) ) {											//gl_FragColor =  vec4(1,1,1,1);return;//signal!
		backlight = texture2D( BacklightMap, offset ).rgb;
		backlight *= NdotNegL;
		
		emissive += backlight * D.rgb;									//gl_FragColor =  vec4(D.rgb,1);return;//signal!
	}
	
 
	vec4 mask = vec4(0.0);
	if ( bool(hasRimlight) || bool(hasSoftlight) ) {					
		mask = vec4( s );												//gl_FragColor =  vec4(mask.rgb,1);return;
	}


	vec3 rim = vec3(0.0);
	if ( bool(hasRimlight) ) {											
		rim = mask.rgb * pow(vec3((1.0 - NdotV)), vec3(rimPower));
		rim *= smoothstep( -0.2, 1.0, dot(-L, V) );
		
		emissive += rim * D.rgb;										//gl_FragColor =  vec4(emissive.rgb,1);return;
	}

	
	vec3 soft = vec3(0.0);
	if ( bool(hasSoftlight) ) {											
		float wrap = (dot(normal, L) + lightingEffect1) / (1.0 + lightingEffect1);
    
		soft = max( wrap, 0.0 ) * mask.rgb * smoothstep( 1.0, 0.0, NdotL );
		soft *= sqrt( clamp( lightingEffect1, 0.0, 1.0 ) );
		
		emissive += soft * D.rgb;											//gl_FragColor =  vec4(emissive,1);return;
	}


	color.rgb = albedo * (diffuse + emissive);	
	color.rgb += spec;
//	color.rgb = tonemap( color.rgb ) / tonemap( vec3(1.0) );   //tonemaps do weirds things sometimes

	color.a = C.a * baseMap.a;

	gl_FragColor = color;
	gl_FragColor.a *= alpha; 
}*/
