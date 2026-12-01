package com.azuki.mazeescape;

import android.app.Activity;
import android.app.AlertDialog;
import android.opengl.GLSurfaceView;
import android.opengl.GLES20;
import android.opengl.Matrix;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class MazeActivity extends Activity {
    private int level;
    private MazeView game;
    private TextView scare;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512);
        getWindow().setFlags(1024,1024);
        level=getIntent().getIntExtra("level",1);
        FrameLayout root=new FrameLayout(this);
        game=new MazeView();
        root.addView(game);
        TextView hud=new TextView(this);
        hud.setText("LEVEL "+level+"     FIND THE GREEN EXIT");
        hud.setTextColor(Color.WHITE); hud.setTextSize(14); hud.setPadding(18,12,18,12);
        hud.setBackgroundColor(0x66000000);
        FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT);
        root.addView(hud,hp);
        Button jump=new Button(this); jump.setText("JUMP");
        FrameLayout.LayoutParams jp=new FrameLayout.LayoutParams(112,76,Gravity.RIGHT|Gravity.BOTTOM);
        jp.setMargins(0,0,30,24); root.addView(jump,jp);
        jump.setOnClickListener(v->game.jump());
        Button pause=new Button(this); pause.setText("Ⅱ");
        FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(64,58,Gravity.RIGHT|Gravity.TOP);
        pp.setMargins(0,10,16,0); root.addView(pause,pp);
        pause.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("PAUSED").setItems(new String[]{"Resume","Restart level","Main menu"},(a,w)->{
            if(w==1) game.reset(); if(w==2) finish();
        }).show());
        scare=new TextView(this); scare.setText("!"); scare.setTextSize(110); scare.setTextColor(Color.RED);
        scare.setGravity(Gravity.CENTER); scare.setBackgroundColor(0x00000000); scare.setVisibility(View.GONE);
        root.addView(scare,new FrameLayout.LayoutParams(-1,-1));
        game.setScareListener(()->runOnUiThread(()->{
            scare.setVisibility(View.VISIBLE); scare.setBackgroundColor(0x99A00000);
            scare.postDelayed(()->{scare.setVisibility(View.GONE);scare.setBackgroundColor(0x00000000);},420);
        }));
        setContentView(root);
    }
    @Override public void onBackPressed() { new AlertDialog.Builder(this).setMessage("Leave this level?").setPositiveButton("Leave",(d,w)->finish()).setNegativeButton("Stay",null).show(); }

    class MazeView extends GLSurfaceView {
        private final World renderer;
        private float downX,downY,lastX,lastY;
        private boolean moving;
        MazeView() {
            super(MazeActivity.this);
            setEGLContextClientVersion(2);
            renderer=new World(MazeActivity.this,level);
            setRenderer(renderer);
            setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        }
        void jump(){renderer.jump();}
        void reset(){renderer.reset();}
        void setScareListener(Runnable r){renderer.scareListener=r;}
        @Override public boolean onTouchEvent(MotionEvent e) {
            float x=e.getX(), y=e.getY();
            if(e.getAction()==MotionEvent.ACTION_DOWN){downX=x;downY=y;lastX=x;lastY=y;moving=x<getWidth()*0.48f;return true;}
            if(e.getAction()==MotionEvent.ACTION_MOVE){
                float dx=x-lastX,dy=y-lastY;
                if(moving){renderer.moveForward(-dy*0.012f);renderer.strafe(dx*0.012f);}
                else {renderer.turn(dx*0.006f);renderer.look(dy*0.003f);}
                lastX=x;lastY=y;return true;
            }
            if(e.getAction()==MotionEvent.ACTION_UP){moving=false;return true;}
            return true;
        }
    }

    static class World implements GLSurfaceView.Renderer {
        private final Activity host;
        private final int level;
        private int[][] maze;
        private int size;
        private float px=1.5f,pz=1.5f,angle=0,pitch=0,eye=0;
        private int program;
        private FloatBuffer cube;
        private int posLoc,colorLoc,mvpLoc,uvLoc,textureLoc;
        private int wallTexture;
        private float[] projection=new float[16],view=new float[16],model=new float[16],mvp=new float[16];
        private long lastScare=0;
        private boolean completed=false;
        Runnable scareListener;
        private final Random random=new Random();
        World(Activity a,int l){host=a;level=l;generate();}
        void generate(){
            size=Math.min(9+level*2,35); if(size%2==0)size++;
            maze=new int[size][size];
            for(int z=0;z<size;z++)for(int x=0;x<size;x++)maze[z][x]=1;
            carve(1,1);
            maze[1][1]=0; maze[size-2][size-2]=2;
            px=1.5f;pz=1.5f;angle=0;pitch=0;eye=0;completed=false;
        }
        void carve(int x,int z){
            int[] dirs={0,1,2,3}; for(int i=3;i>0;i--){int j=random.nextInt(i+1),t=dirs[i];dirs[i]=dirs[j];dirs[j]=t;}
            for(int d:dirs){int dx=d==0?2:d==1?-2:0,dz=d==2?2:d==3?-2:0;int nx=x+dx,nz=z+dz;
                if(nx>0&&nz>0&&nx<size-1&&nz<size-1&&maze[nz][nx]==1){maze[z+dz/2][x+dx/2]=0;maze[nz][nx]=0;carve(nx,nz);}}
        }
        public void onSurfaceCreated(GL10 gl,EGLConfig c){
            GLES20.glClearColor(0.025f,0.035f,0.04f,1);GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            String vs="attribute vec4 aPos; attribute vec2 aUV; uniform mat4 uMVP; varying vec2 vUV; void main(){vUV=aUV;gl_Position=uMVP*aPos;}";
            String fs="precision mediump float; uniform vec4 uColor; uniform sampler2D uTexture; varying vec2 vUV; void main(){gl_FragColor=texture2D(uTexture,vUV)*uColor;}";
            int v=shader(GLES20.GL_VERTEX_SHADER,vs),f=shader(GLES20.GL_FRAGMENT_SHADER,fs);
            program=GLES20.glCreateProgram();GLES20.glAttachShader(program,v);GLES20.glAttachShader(program,f);GLES20.glLinkProgram(program);
            posLoc=GLES20.glGetAttribLocation(program,"aPos");
            uvLoc=GLES20.glGetAttribLocation(program,"aUV");
            colorLoc=GLES20.glGetUniformLocation(program,"uColor");
            mvpLoc=GLES20.glGetUniformLocation(program,"uMVP");
            textureLoc=GLES20.glGetUniformLocation(program,"uTexture");
            float[] a={
                -.5f,-.5f,.5f, .5f,-.5f,.5f, .5f,.5f,.5f, -.5f,-.5f,.5f, .5f,.5f,.5f, -.5f,.5f,.5f,
                .5f,-.5f,-.5f, -.5f,-.5f,-.5f, -.5f,.5f,-.5f, .5f,-.5f,-.5f, -.5f,.5f,-.5f, .5f,.5f,-.5f,
                -.5f,.5f,.5f, .5f,.5f,.5f, .5f,.5f,-.5f, -.5f,.5f,.5f, .5f,.5f,-.5f, -.5f,.5f,-.5f,
                -.5f,-.5f,-.5f, .5f,-.5f,-.5f, .5f,-.5f,.5f, -.5f,-.5f,-.5f, .5f,-.5f,.5f, -.5f,-.5f,.5f,
                .5f,-.5f,.5f, .5f,-.5f,-.5f, .5f,.5f,-.5f, .5f,-.5f,.5f, .5f,.5f,-.5f, .5f,.5f,.5f,
                -.5f,-.5f,-.5f, -.5f,-.5f,.5f, -.5f,.5f,.5f, -.5f,-.5f,-.5f, -.5f,.5f,.5f, -.5f,.5f,-.5f
            };
            cube=ByteBuffer.allocateDirect(36*5*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            float[] uv={0,1,1,1,1,0,0,1,1,0,0,0};
            for(int face=0;face<6;face++) for(int vertex=0;vertex<6;vertex++) {
                int k=(face*6+vertex)*3;
                cube.put(a[k]).put(a[k+1]).put(a[k+2]);
                cube.put(uv[(vertex%6)*2]).put(uv[(vertex%6)*2+1]);
            }
            cube.position(0);
            createWallTexture();
        }
        void createWallTexture() {
            Bitmap bitmap=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(bitmap);
            Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setColor(Color.rgb(39,36,34));
            canvas.drawColor(Color.rgb(35,32,30));
            Random noise=new Random(17);
            int brickH=32,brickW=64;
            for(int row=0;row<8;row++) {
                int offset=(row%2)*32;
                for(int col=-1;col<5;col++) {
                    int x=col*brickW+offset,y=row*brickH;
                    int shade=68+noise.nextInt(45);
                    int red=shade+noise.nextInt(18);
                    int green=shade/2+noise.nextInt(12);
                    int blue=shade/2+noise.nextInt(10);
                    paint.setColor(Color.rgb(Math.min(150,red),Math.min(105,green),Math.min(100,blue)));
                    Rect r=new Rect(x+2,y+2,x+brickW-2,y+brickH-2);
                    canvas.drawRect(r,paint);
                    paint.setColor(Color.argb(65,10,8,7));
                    canvas.drawRect(x+3,y+3,x+brickW-4,y+7,paint);
                    paint.setColor(Color.argb(55,220,180,145));
                    canvas.drawLine(x+5,y+brickH-4,x+brickW-6,y+brickH-4,paint);
                    paint.setColor(Color.argb(80,12,35,20));
                    if(noise.nextInt(4)==0) canvas.drawOval(x+8,y+8,x+28,y+14,paint);
                    paint.setColor(Color.argb(70,8,8,8));
                    for(int n=0;n<5;n++) {
                        float sx=x+noise.nextInt(brickW),sy=y+noise.nextInt(brickH);
                        canvas.drawCircle(sx,sy,1+noise.nextInt(2),paint);
                    }
                }
            }
            int[] ids=new int[1];
            GLES20.glGenTextures(1,ids,0);
            wallTexture=ids[0];
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,wallTexture);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR_MIPMAP_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_REPEAT);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_REPEAT);
            android.opengl.GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,bitmap,0);
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
            bitmap.recycle();
        }

        int shader(int type,String src){int s=GLES20.glCreateShader(type);GLES20.glShaderSource(s,src);GLES20.glCompileShader(s);return s;}
        public void onSurfaceChanged(GL10 gl,int w,int h){GLES20.glViewport(0,0,w,h);Matrix.perspectiveM(projection,0,70,(float)w/h,.08f,90f);}
        public void onDrawFrame(GL10 gl){
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);
            float fx=(float)Math.sin(angle),fz=(float)-Math.cos(angle);
            Matrix.setLookAtM(view,0,px,1.15f+eye,pz,px+fx,1.15f+eye+pitch,pz+fz,0,1,0);
            GLES20.glUseProgram(program);
            for(int z=0;z<size;z++)for(int x=0;x<size;x++)if(maze[z][x]!=0){
                float[] col=maze[z][x]==2?new float[]{.12f,.8f,.38f,1}:new float[]{.34f,.20f,.17f,1};
                draw(x+.5f,.5f,z+.5f,1,1,1,col);
            }
            draw(size-1.5f,.35f,size-1.5f,.55f,.7f,.55f,new float[]{.1f,.9f,.3f,1});
            if(random.nextInt(1600)==1 && System.currentTimeMillis()-lastScare>9000){lastScare=System.currentTimeMillis();if(scareListener!=null)scareListener.run();}
            if(!completed && Math.abs(px-(size-1.5f))<.55f&&Math.abs(pz-(size-1.5f))<.55f){
                completed=true;
                host.runOnUiThread(()->{
                    android.content.Intent data=new android.content.Intent();
                    data.putExtra("nextLevel",level+1);
                    host.setResult(Activity.RESULT_OK,data);
                    host.finish();
                });
            }
        }
        void draw(float x,float y,float z,float sx,float sy,float sz,float[] color){
            Matrix.setIdentityM(model,0);Matrix.translateM(model,0,x,y,z);Matrix.scaleM(model,0,sx,sy,sz);
            Matrix.multiplyMM(mvp,0,view,0,model,0);float[] out=new float[16];Matrix.multiplyMM(out,0,projection,0,mvp,0);
            GLES20.glUniformMatrix4fv(mvpLoc,1,false,out,0);GLES20.glUniform4fv(colorLoc,1,color,0);
            cube.position(0);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,wallTexture);
            GLES20.glUniform1i(textureLoc,0);
            GLES20.glEnableVertexAttribArray(posLoc);
            GLES20.glEnableVertexAttribArray(uvLoc);
            GLES20.glVertexAttribPointer(posLoc,3,GLES20.GL_FLOAT,false,20,cube);
            cube.position(3);
            GLES20.glVertexAttribPointer(uvLoc,2,GLES20.GL_FLOAT,false,20,cube);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,36);
            GLES20.glDisableVertexAttribArray(posLoc);
            GLES20.glDisableVertexAttribArray(uvLoc);
        }
        boolean blocked(float x,float z){int ix=(int)Math.floor(x),iz=(int)Math.floor(z);return ix<0||iz<0||ix>=size||iz>=size||maze[iz][ix]==1;}
        void moveForward(float v){float nx=px+(float)Math.sin(angle)*v,nz=pz-(float)Math.cos(angle)*v;if(!blocked(nx,pz))px=nx;if(!blocked(px,nz))pz=nz;}
        void strafe(float v){float nx=px+(float)Math.cos(angle)*v,nz=pz+(float)Math.sin(angle)*v;if(!blocked(nx,pz))px=nx;if(!blocked(px,nz))pz=nz;}
        void turn(float v){angle+=v;}
        void look(float v){pitch=Math.max(-.45f,Math.min(.45f,pitch+v));}
        void jump(){eye=.28f;new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->eye=0,260);}
        void reset(){generate();}
    }
}