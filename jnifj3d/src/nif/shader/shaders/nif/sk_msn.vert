#version 410 core


uniform vec4 glLightModelambient;
struct lightSource
{
	 //position.w = 0.0f;// 0 means directional light, dir light has position premult * -1
	 vec4 position;// NOTE! these are pre multiplied by glViewMatrix	 
	 vec4 diffuse;
	 vec4 specular;
	 float constantAttenuation, linearAttenuation, quadraticAttenuation;
	 float spotCutoff, spotExponent;
	 vec3 spotDirection;
};

uniform int numberOfLights;
const int maxLights = 4;
uniform lightSource glLightSource[maxLights];

uniform mat4 textureTransform;

out vec3 LightDirs[maxLights]; //made into many, but 0th is still treated special in frag
out vec3 ViewDir;

out vec2 texCoord;

flat out vec4 A;
out vec4 C;
flat out vec4 Ds[maxLights]; //made into many, but 0th is still treated special in frag

//#include "uniforms.glsl"
float	toneMapScale = 1.0;				// 1.0 = full tone mapping//https://github.com/fo76utils/nifskope/blob/develop/src/gl/glcontext.cpp#L803
float	brightnessScale = 1.0;			//https://github.com/fo76utils/nifskope/blob/develop/src/gl/glcontext.cpp#L803    

uniform mat4 glModelViewMatrix;
uniform mat4 glModelViewProjectionMatrix;

uniform vec4 vertexColorOverride;	// components greater than zero replace the vertex color

in vec4 glVertex;         
in vec4 glColor;       
in vec2 glMultiTexCoord0; 

//#define BT_POSITION_ONLY 1
//#include "bonetransform.glsl"

void main()
{
	vec4 v = vec4( glVertex.xyz, 1.0 );

	//if ( boneWeights[0].x > 0.0 && doSkinning )
	//	boneTransform( v );

	v = glModelViewMatrix * v;
	gl_Position = glModelViewProjectionMatrix * glVertex;	
	texCoord = (textureTransform * vec4(glMultiTexCoord0,0.0,1.0)).st;	

	//if ( projectionMatrix[3][3] == 1.0 )
	//	ViewDir = vec3(0.0, 0.0, 1.0);	// orthographic view
	//else
		ViewDir = -v.xyz;
	//TODO: find my directional vs point light w thing code, nif code only has directional	
	for(int i = 0; i < numberOfLights; i++) {
		LightDirs[i] = glLightSource[i].position.xyz;												
	}

	A = vec4( sqrt(glLightModelambient.rgb) * 0.375, toneMapScale );
	C = mix( glColor, vertexColorOverride, greaterThan( vertexColorOverride, vec4( 0.0 ) ) );
	for(int i = 0; i < numberOfLights; i++)
		Ds[i] = vec4( sqrt(glLightSource[i].diffuse.rgb), brightnessScale );
}