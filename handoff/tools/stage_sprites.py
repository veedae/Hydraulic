# Stages the working tree without the renderer pose changes
import subprocess, sys
R='/home/user/Hydraulic/'; B='shared/src/main/java/org/geysermc/hydraulic/entity/'
def cur(p): return open(R+p).read()
def head(p): return subprocess.run(['git','-C',R,'show','HEAD:'+p],capture_output=True,text=True,check=True).stdout
def stage(p,s):
    h=subprocess.run(['git','-C',R,'hash-object','-w','--stdin'],input=s,capture_output=True,text=True,check=True).stdout.strip()
    subprocess.run(['git','-C',R,'update-index','--cacheinfo','100644,'+h+','+p],check=True)
def cut(s,a,b): i=s.index(a); return s[i:s.index(b,i)]
def rep(s,a,b): assert s.count(a)==1,a; return s.replace(a,b)

p=B+'EntityScanner.java'; c=cur(p); s=head(p)
s=rep(s,"    private final List<GeckoLibEntity> geckoLibEntities = new ArrayList<>();\n","    private final List<GeckoLibEntity> geckoLibEntities = new ArrayList<>();\n    private final List<SpriteEntity> spriteEntities = new ArrayList<>();\n")
s=rep(s,"        this.geckoLibEntities.clear();\n","        this.geckoLibEntities.clear();\n        this.spriteEntities.clear();\n")
m='                if (model == null) {\n                    this.logger.debug("Could not find the model layer'
s=rep(s,m,cut(c,"                SpriteEntity sprite","                if (model == null) {\n                    this.logger.debug(\"Could not find the model layer")+m)
m="    @Nullable\n    private Renderer renderer("
s=rep(s,m,cut(c,"    /**\n     * Gets the entities the last scan found drawn without a model",m)+m)
stage(p,s)

p=B+'RendererReader.java'; c=cur(p); s=head(p)
s=rep(s,'    private static final String IDENTIFIER =','''    private static final String SCALE = "scale";
    private static final String POSE_STACK = "com/mojang/blaze3d/vertex/PoseStack";
    private static final String ITEM_RENDER_STATE = "net/minecraft/client/renderer/item/ItemStackRenderState";
    private static final String ITEM_DISPLAY_CONTEXT = "net/minecraft/world/item/ItemDisplayContext";
    private static final String IDENTIFIER =''')
i=s.index("        return new RendererSummary(rendererClass"); j=s.index("    }\n",i)
s=s[:i]+'''        Summary extract = this.method(rendererClass, VanillaModels.EXTRACT_RENDER_STATE);
        return new RendererSummary(rendererClass, constructor, extract, submit,
                this.resolve(model, rendererClass, constructor, 0), this.resolve(texture, rendererClass, constructor, 0),
                submit == null || submitted != null ? null : this.itemScale(submit, extract, rendererClass, constructor));
'''+s[j:]
m="    @Nullable\n    private Summary method("
s=rep(s,m,cut(c,"    @Nullable\n    private Float itemScale(",m)+m)
stage(p,s)

p=B+'RendererSummary.java'; s=cur(p)
s=rep(s," * @param living whether it draws a living entity\n","")
s=rep(s," * @param pose the transforms it applies before drawing the model, or null if they aren't known\n","")
s=rep(s,"@Nullable Float itemScale,\n                       boolean living, @Nullable List<PoseStep> pose) {","@Nullable Float itemScale) {")
stage(p,s)
