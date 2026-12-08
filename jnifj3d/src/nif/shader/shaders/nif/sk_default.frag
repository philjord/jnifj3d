#version 410

//uniform int alphaTestEnabled;
//uniform int alphaTestFunction;
//uniform float alphaTestValue;


// "uniforms.glsl"
mat3 envMapRotation;				// view space to environment map
float glowScaleSRGB = 1.0f;    //https://github.com/fo76utils/nifskope/blob/develop/src/gl/glcontext.cpp#L808
	
uniform sampler2D BaseMap;
uniform sampler2D NormalMap;
uniform sampler2D GlowMap;
uniform sampler2D HeightMap;
uniform sampler2D LightMask;
uniform sampler2D BacklightMap;
uniform sampler2D EnvironmentMap;
uniform samplerCube CubeMap;

uniform vec3 specColor;
uniform float specStrength;
uniform float specGlossiness;

uniform bool hasGlowMap;
uniform vec3 glowColor;
uniform float glowMult;

uniform float alpha;
uniform int alphaFlags;			// bits 0 to 2: alpha test mode, bit 3: alpha blending enabled
uniform float alphaThreshold;

uniform vec3 tintColor;

uniform bool hasHeightMap;
//uniform vec2 uvScale;//textureTransform in .vert instead
//uniform vec2 uvOffset;

uniform bool hasEmit;
uniform bool hasSoftlight;
uniform bool hasBacklight;
uniform bool hasRimlight;
uniform bool hasTintColor;
uniform bool hasCubeMap;
uniform bool hasEnvMask;

uniform float lightingEffect1;
uniform float lightingEffect2;

uniform float envReflection;

uniform int numberOfLights;
const int maxLights = 4;
in vec3 LightDirs[maxLights];
in vec3 ViewDir;
vec3 LightDir = LightDirs[0];//keep the 0th the same

in vec2 texCoord;

flat in vec4 A;
in vec4 C;
flat in vec4 Ds[maxLights];
vec4 D = Ds[0];//keep the 0th the same

in mat3 btnMatrix;

out vec4 fragColor;

mat3 btnMatrix_norm = mat3(normalize(btnMatrix[0]), normalize(btnMatrix[1]), normalize(btnMatrix[2]));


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

vec3 toGrayscale(vec3 color)
{
	return vec3(dot(vec3(0.3, 0.59, 0.11), color));
}

void main( void )
{					
	vec2 offset = texCoord.st;//* uvScale + uvOffset; // these 2 now in vert as textureTransform

	vec3 E = normalize(ViewDir);								//ViewDir is identical							
	
	if ( hasHeightMap ) {								//Not tested yet
		float height = texture( HeightMap, offset ).r;	
		offset += normalize(ViewDir * btnMatrix_norm).xy * (height * 0.08 - 0.04); 
	}

	vec4 baseMap = texture( BaseMap, offset );										

	vec4 color = vec4( baseMap.rgb, 1.0 );     
	
	if ( alphaFlags > 0 ) {									//Not tested yet
		float	a = C.a * baseMap.a * alpha;
		// 0: always, 1: <, 2: ==, 3: <=, 4: >, 5: !=, 6: >=, 7: never
		int	m = ( a < alphaThreshold ? 0x2B2B : ( a > alphaThreshold ? 0x7171 : 0x4D4D ) );
		if ( ( m & ( 1 << alphaFlags ) ) == 0 )
			discard;
		if ( ( alphaFlags & 8 ) != 0 )
			color.a = a;									
	}
	
	//TODO: ra props are sometimes sent through like NiAlphaProperty
	/*if(alphaTestEnabled != 0) {	
		float combinedA = baseMap.a * C.a;
		if(alphaTestFunction==512)discard;//never (never keep it)
		else if(alphaTestFunction==513 && !(combinedA < alphaTestValue))discard;
		else if(alphaTestFunction==514 && !(combinedA == alphaTestValue))discard;
		else if(alphaTestFunction==515 && !(combinedA <= alphaTestValue))discard;				
		else if(alphaTestFunction==516 && !(combinedA > alphaTestValue))discard;
		else if(alphaTestFunction==517 && !(combinedA != alphaTestValue))discard;
		else if(alphaTestFunction==518 && !(combinedA >= alphaTestValue))discard;			
		//alphaTestFunction==519//always (always keep it)
	}*/
	
	vec4 normalMap = texture( NormalMap, offset ).xzya;	//z<>y	//perfectly identical (lots blue some red and green) loaded from .dds so not surprising
	normalMap.z = 2.0 - normalMap.z;//bonus attempt to reverse the y in the z slot
	
	vec4 glowMap = texture( GlowMap, offset );							//Not tested yet
	
					//NOTES: 
					//normalMap.rgb is identical
					
					//btnMatrix_norm has the n,t,b comps swapped and a swapped normalMatrix, so is it just a swapped value?
																						//fragColor =vec4(btnMatrix_norm[0],1);return;
					 
					//btnMatrix_norm[0] is the same when level
					//but reversed as it tilts down and up (that is down is the same as up and vis versa)
					//btnMatrix_norm[1] btnMatrix_norm[2]  is like [0]
					//I see [0] has the right swap between y and z but [1] appears to show no swap?
					//[2] has swaps but not the same ones
					
	vec3 normal = normalize(btnMatrix_norm * (normalMap.rgb * 2.0 - 1.0));            	//fragColor =vec4(normal,1);return;
	
					//ViewDir and E are identical (with debugger code)	
					//NifSkope LightDir, is in G=Y mine is in B=Z
					//NifSkope normals are identical in init position but diverge as orbited, caused by btnMatrix_norm
																						
	
	
	vec3 L = normalize(LightDir);															//fragColor =vec4(LightDir,1);return;								
	vec3 R = reflect(-L, normal);															//fragColor =vec4(R,1);return;// R is not the same L is YZ swapped and normal is too
	vec3 H = normalize( L + E );																//fragColor =vec4(H,1);return;//H not the same E is but L is LightDir with swap
	
	float NdotL = max( dot(normal, L), 0.0 );
	float NdotH = max( dot(normal, H), 0.0 );
	float EdotN = max( dot(normal, E), 0.0 );												// Note E is OpenGL coords (and identical)
	float NdotNegL = max( dot(normal, -L), 0.0 );

	vec3 reflected = reflect( -E, normal );
	vec3 reflectedWS = envMapRotation * reflected;

	vec3 albedo = baseMap.rgb * C.rgb;														//fragColor =vec4(albedo,1);return;			
	vec3 diffuse = A.rgb + (D.rgb * NdotL);													//fragColor =vec4(diffuse,1);return;		// all 3 comps appear identical, but summation is stronger for mine?
	
	
	//////////////////////////////
	//My code add in the other lights, but not for spec or envMap at this point!
	//get 1 light working first
	for(int i = 1; i < numberOfLights; i++) {//notice starts from 1 as 0 is already in
		vec3 L2 = normalize(LightDirs[i]);
		float NdotL2 = max( dot(normal, L2), 0.0 );			
		diffuse += (Ds[i].rgb * NdotL2);// looks like the green one is 90 deg out
	}
	///////////////////////////
	

	// Environment
	if ( hasCubeMap && false) { //FIXME: turned off for now and in the code
		vec4 cube = texture( CubeMap, reflectedWS );
		cube.rgb *= envReflection;
		
		if ( hasEnvMask ) {
			vec4 env = texture( EnvironmentMap, offset );
			cube.rgb *= env.r;
		} else {
			cube.rgb *= normalMap.a;
		}
		

		albedo += cube.rgb;
	}

	// Emissive & Glow
	vec3 emissive = vec3(0.0);
	if ( hasEmit ) {
		emissive += glowColor * glowMult;
		
		if ( hasGlowMap ) {
			emissive *= glowMap.rgb;
		}
	}

	// Specular
	vec3 spec = clamp( specColor * specStrength * normalMap.a * pow(NdotH, specGlossiness), 0.0, 1.0 );
	spec *= D.rgb;

	vec3 backlight = vec3(0.0);
	if ( hasBacklight ) {
		backlight = texture( BacklightMap, offset ).rgb;
		backlight *= NdotNegL;
		
		emissive += backlight * D.rgb;
	}

	vec4 mask = vec4(0.0);
	if ( hasRimlight || hasSoftlight ) {
		mask = texture( LightMask, offset );
	}

	vec3 rim = vec3(0.0);
	if ( hasRimlight ) {
		rim = mask.rgb * pow(vec3((1.0 - EdotN)), vec3(lightingEffect2));
		rim *= smoothstep( -0.2, 1.0, dot(-L, E) );
		
		emissive += rim * D.rgb;
	}
	
	vec3 soft = vec3(0.0);
	if ( hasSoftlight ) {
		float wrap = (dot(normal, L) + lightingEffect1) / (1.0 + lightingEffect1);

		soft = max( wrap, 0.0 ) * mask.rgb * smoothstep( 1.0, 0.0, NdotL );
		soft *= sqrt( clamp( lightingEffect1, 0.0, 1.0 ) );
		
		emissive += soft * D.rgb;
	}
	
	if ( hasTintColor ) {
		albedo *= tintColor;
	}

	color.rgb = albedo * (diffuse + emissive * glowScaleSRGB) + spec;					//fragColor =vec4(color.rgb ,1);return;
	color.rgb = tonemap( color.rgb );	
	fragColor = color;						
												//color.rgb = tonemap( vec3(0.5,0.5,0.5 ));	
												//fragColor = color;
												//fragColor = vec4(-A.a/2,-D.a/2,0,1);												
												//fragColor =vec4(numberOfLights==1?1:0,numberOfLights==2?1:0,numberOfLights==3?1:0,1);return; 
}
