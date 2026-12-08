#version 410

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

out mat3 btnMatrix;

flat out vec4 A;
out vec4 C;
flat out vec4 Ds[maxLights]; //made into many, but 0th is still treated special in frag

//#include "uniforms.glsl"
float	toneMapScale = 1.0;				// 1.0 = full tone mapping//https://github.com/fo76utils/nifskope/blob/develop/src/gl/glcontext.cpp#L803
float	brightnessScale = 1.0;			//https://github.com/fo76utils/nifskope/blob/develop/src/gl/glcontext.cpp#L803    

uniform mat4 glModelViewMatrix;
uniform mat4 glModelViewProjectionMatrix;
uniform mat3 glNormalMatrix;				// in row-major order 		//NOTE is this the case for my glNormalMatrix?


uniform vec4 vertexColorOverride;	// components greater than zero replace the vertex color

in vec4 glVertex;         
in vec4 glColor;       
in vec3 glNormal; 
in vec3 tangent;
in vec3 bitangent;
in vec2 glMultiTexCoord0; 


void main( void )
{
	vec4 v = vec4( glVertex.xyz, 1.0 );
	vec3 n = glNormal;
	vec3	 t = tangent;
	vec3	 b = bitangent;	
	
	//if ( boneWeights[0].x > 0.0 && doSkinning )
	//	boneTransform( v, n, t, b );
	
	v = glModelViewMatrix * v;
	gl_Position = glModelViewProjectionMatrix * glVertex;	
	texCoord = (textureTransform * vec4(glMultiTexCoord0,0.0,1.0)).st;	
		
	btnMatrix[2] = normalize( n * glNormalMatrix );	//my btnMatrix is not identical to NifSkope but appears to be the correct swappers
	btnMatrix[1] = normalize( t * glNormalMatrix );
	btnMatrix[0] = normalize( b * glNormalMatrix );

	//if ( projectionMatrix[3][3] == 1.0 )
	//	ViewDir = vec3(0.0, 0.0, 1.0);	// orthographic view
	//else
		ViewDir = -v.xyz;  //NOTE WELL NifSkope appears to use OpenGL coords so the ViewDir equals JNifSkope
		
	//TODO: find my directional vs point light w thing code, nif code only has directional	
	for(int i = 0; i < numberOfLights; i++) {
		LightDirs[i] = glLightSource[i].position.xyz;  //NOTE the pre mult is removed in the 3DTools JoglesPipeline
														//DEBUGGER how about if light is the same?
														LightDirs[i] = vec3(glLightSource[i].position.x,-glLightSource[i].position.z,glLightSource[i].position.y);
	}
		
	A = vec4( sqrt(glLightModelambient.rgb) * 0.375, toneMapScale );
	C = mix( glColor, vertexColorOverride, greaterThan( vertexColorOverride, vec4( 0.0 ) ) );										
	for(int i = 0; i < numberOfLights; i++)
		Ds[i] = vec4( sqrt(glLightSource[i].diffuse.rgb), brightnessScale );
}