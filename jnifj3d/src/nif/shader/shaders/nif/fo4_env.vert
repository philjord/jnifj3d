#version 410

// best location is the shaders folder in nifskope so I can debug both
// found here locally C:\temp\NifSkope\shaders\fo4_default.*
// online code for NifSkope 2.0 Dev11 here:
//https://github.com/fo76utils/nifskope/blob/develop/res/shaders/fo4_default.vert


//where did this go? varying vec3 v;// wait what it's a repeat?


out vec3 LightDir; //out vec3 LightDir;

//out vec3 ViewVec;//umm.. what?
out vec3 ViewDir;//out vec3 ViewDir;

out vec2 glTexCoord0; //out vec2 texCoord;

out mat3 btnMatrix; //out mat3 btnMatrix;

flat out vec4 A; //flat out vec4 A;
out vec4 C; //out vec4 C;
flat out vec4 D; //flat out vec4 D;

//TODO: need to define a envMapRotation as a const in the code
uniform mat3 envMapRotation;
flat out mat3 reflMatrix;

//#include "uniforms.glsl"
struct lightSource
{
	 vec4 position;// w=0 means directional light, w=1.0 means positional
	 vec4 diffuse;
	 vec4 specular;
	 float constantAttenuation, linearAttenuation, quadraticAttenuation;
	 float spotCutoff, spotExponent;
	 vec3 spotDirection;
};

uniform int numberOfLights;
const int maxLights = 3;
uniform lightSource glLightSource[maxLights];
uniform vec4 glLightModelambient;


uniform mat3 glNormalMatrix; //uniform mat3 normalMatrix;			// in row-major order
uniform mat4 glModelViewMatrix; //uniform mat4 modelViewMatrix;
uniform mat4 glModelViewProjectionMatrix; //same as proj and view in uniforms



uniform int ignoreVertexColors;
//uniform vec4 vertexColorOverride;	// components greater than zero replace the vertex color
//TODO: vertexColorOverride gets rid of this + ignoreVertexColors 
struct material
{
	int lightEnabled;
 	vec4 ambient;
 	vec4 diffuse;
 	vec4 emission; 
 	vec3 specular;
 	float shininess;
};
uniform material glFrontMaterial;



uniform mat4 textureTransform;//this is uvOffset and uvScale in the frag





in vec4 glVertex; //layout ( location = 0 ) in vec3	vertexPosition;
in vec4 glColor;  //layout ( location = 1 ) in vec4	vertexColor;
in vec3 glNormal; //layout ( location = 2 ) in vec3	normalVector;
in vec3 tangent;  //layout ( location = 3 ) in vec3	tangentVector;
in vec3 binormal; //layout ( location = 4 ) in vec3	bitangentVector;
in vec2 glMultiTexCoord0; //layout ( location = 7 ) in vec2	multiTexCoord0;

void main()
{
	vec4 v = vec4(glVertex.xyz, 1.0); //vec4	 v = vec4( vertexPosition, 1.0 );
	vec3	 n = glNormal; //vec3	 n = normalVector;
	vec3	 t = tangent; //vec3	 t = tangentVector;
	vec3	 b = binormal; //vec3	 b = bitangentVector;

	//NOTUSED if ( boneWeights[0].x > 0.0 && doSkinning )
	//NOTUSED	boneTransform( v, n, t, b );

	v = glModelViewMatrix * v; //v = modelViewMatrix * v;
	gl_Position = glModelViewProjectionMatrix * glVertex; //gl_Position = projectionMatrix * v;
	glTexCoord0 = (textureTransform * vec4(glMultiTexCoord0,0.0,1.0)).st; //texCoord = multiTexCoord0;

	btnMatrix[2] = normalize( n * glNormalMatrix ); //btnMatrix[2] = normalize( n * normalMatrix );
	btnMatrix[1] = normalize( t * glNormalMatrix ); //btnMatrix[1] = normalize( t * normalMatrix );
	btnMatrix[0] = normalize( b * glNormalMatrix ); //btnMatrix[0] = normalize( b * normalMatrix );

	reflMatrix = envMapRotation; //TODO: pass something sensible in!
	reflMatrix[0][2] *= -1.0;
	reflMatrix[1][2] *= -1.0;
	reflMatrix[2][2] *= -1.0;

	//NOTUSED if ( projectionMatrix[3][3] == 1.0 )
	//NOTUSED	ViewDir = vec3(0.0, 0.0, 1.0);	// orthographic view
	//NOTUSED else
		ViewDir = -v.xyz;
	
	//https://stackoverflow.com/questions/47992011/opengl-directional-light-shader
	//TODO: I've been forced to lose directional test vs w==1.0!	but it looks like a dude anyway
	LightDir = glLightSource[0].position.xyz; //LightDir = lightSourcePosition[0].xyz;

	A = glLightModelambient; //A = vec4( sqrt(lightSourceAmbient.rgb) * 0.375, toneMapScale );
	if( ignoreVertexColors != 0) 
		C = glFrontMaterial.diffuse; 
	else 
		C = glColor;
	 //C = mix( vertexColor, vertexColorOverride, greaterThan( vertexColorOverride, vec4( 0.0 ) ) );
	 
	 float brightnessScale = 10.0;//TODO: should pass this in as a global
	 D = vec4( sqrt(glLightSource[0].diffuse.rgb), brightnessScale ); //D = vec4( sqrt(lightSourceDiffuse[0].rgb), brightnessScale );
}




/*
void mainold( void )
{
	gl_Position = glModelViewProjectionMatrix * glVertex;
	
	glTexCoord0 = (textureTransform * vec4(glMultiTexCoord0,0.0,1.0)).st;	
	
	N = normalize(glNormalMatrix * glNormal);
	t = normalize(glNormalMatrix * tangent);
	b = normalize(glNormalMatrix * binormal);
	
	vec3 v = vec3(glModelViewMatrix * glVertex);
	
	mat3 tbnMatrix = mat3(b.x, t.x, N.x,
                          b.y, t.y, N.y,
                          b.z, t.z, N.z);  

	
	ViewVec = -v.xyz;
	//https://stackoverflow.com/questions/47992011/opengl-directional-light-shader	
	if(glLightSource[0].position.w == 1.0)
		LightDir = vec3(mat4(tbnMatrix) * vec4(-glLightSource[0].position.xyz, 1.0));
	else
		LightDir = tbnMatrix * -glLightSource[0].position.xyz;	
	
	A = glLightModelambient;
	if( ignoreVertexColors != 0) 
		C = glFrontMaterial.diffuse; 
	else 
		C = glColor;
	D = glLightSource[0].diffuse;
	
	//if( bool(isVertexAlphaAnimation) )
	//	C.a = 1.0;
}*/