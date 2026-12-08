#version 410 core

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

out vec3 LightDir; //note single light
out vec3 ViewDir;

out vec2 texCoord;

out vec3 N;

out vec4 C;

//#include "uniforms.glsl"

uniform mat3 glNormalMatrix;			// in row-major order
uniform mat4 glModelViewMatrix;
uniform mat4 glModelViewProjectionMatrix;

uniform vec4 vertexColorOverride;	// components greater than zero replace the vertex color

in vec4 glVertex;         
in vec4 glColor;       
in vec3 glNormal; 
in vec2 glMultiTexCoord0; 

//#define BT_NO_TANGENTS 1
//#include "bonetransform.glsl"

void main()
{
	vec4 v = vec4( glVertex.xyz, 1.0 );
	vec3 n = glNormal;

	//if ( boneWeights[0].x > 0.0 && doSkinning )
	//	boneTransform( v, n );

	v = glModelViewMatrix * v;
	gl_Position = glModelViewProjectionMatrix * glVertex;	
	texCoord = (textureTransform * vec4(glMultiTexCoord0,0.0,1.0)).st;

	N = normalize( n * glNormalMatrix );

	//if ( projectionMatrix[3][3] == 1.0 )
	//	ViewDir = vec3(0.0, 0.0, 1.0);	// orthographic view
	//else
		ViewDir = -v.xyz;
	LightDir = glLightSource[0].position.xyz;

	C = mix( glColor, vertexColorOverride, greaterThan( vertexColorOverride, vec4( 0.0 ) ) );
}
