package mcjty.rftoolsdim.dimension.descriptor;

public class DescriptorError extends Exception {

    public static DescriptorError ERROR(Code code) {
        return new DescriptorError(code);
    }

    public static DescriptorError ERROR(Code code, String data) {
        return new DescriptorError(code, data);
    }

    public static final DescriptorError OK = new DescriptorError(Code.OK);

    private final Code code;
    private final String data;

    public DescriptorError(Code code, String data) {
        this.code = code;
        this.data = data;
    }

    public DescriptorError(Code code) {
        this.code = code;
        this.data = null;
    }

    public Code getCode() {
        return code;
    }

    public String getData() {
        return data;
    }

    public String getMessage() {
        if (data == null) {
            return code.getMessage();
        } else {
            return code.getMessage() + " " + data;
        }
    }

    public enum Code {
        OK(null),
        ONLY_ONE_BIOME_CONTROLLER("You can only have one biome controller!"),
        ONLY_ONE_TERRAIN("You can only have one terrain type!"),
        ONLY_ONE_TIME("You can only have one time dimlet!"),
        ONLY_ONE_BLOCK("Terrain dimlet only supports one block!"),
        NO_TAGS("Terrain dimlet doesn't support tags! Only features"),
        CONFLICTING_STRUCTURES("Use Structure: Default or Structure: None alone, or use only explicit structures."),
        CONFLICTING_OCEANS("Choose either Waterworld or No Oceans."),
        WATERWORLD_TERRAIN("Waterworld needs Normal or Cavern terrain."),
        TERRAIN_FLUID("A terrain Fluid dimlet needs Normal or Cavern terrain with oceans enabled."),
        CONFLICTING_FEATURES("Use Feature: None alone or choose features to generate."),
        FEATURE_FLUID("Put a feature Fluid dimlet before Liquid Cubes or Liquid Spheres."),
        FEATURE_NONE_BLOCK("Remove materials from Feature: None or choose a feature that uses them."),
        FEATURE_CONTROL_MODIFIER("Clean and No Dimlet Buildings do not take Block, Tag, or Fluid modifiers."),
        BAD_RUNTIME_DIMLET("Invalid or missing Mob, Weather, or Effect selection."),
        BAD_STRUCTURE("Invalid structure ID or tag."),
        BAD_BLOCK("Bad block!"),
        BAD_FLUID("Bad fluid!"),
        ONLY_ONE_FLUID("Terrain supports only one fluid!"),
        FLUID_HAS_NO_BLOCK("Fluid has no block!"),
        BAD_FEATURE("Bad feature!"),
        BAD_TIME("Bad time!"),
        BAD_ATTRIBUTE("Bad attribute!"),
        BAD_ADMIN_TYPE("Bad admin type!"),
        BAD_TERRAIN_TYPE("Bad terrain type!"),
        BAD_BIOME_CONTROLLER("Bad biome controller!"),
        DANGLING_BLOCKS("Dangling blocks! Blocks should come before either a terrain or a feature!"),
        DANGLING_FLUIDS("Dangling fluids! Fluids should come before either a terrain or a feature!"),
        DANGLING_ATTRIBUTES("Dangling attributes! Attributes should come before a terrain!"),
        DANGLING_TAGS("Dangling tags! Tags should come before a feature!"),
        UNSUITABLE_BASE_BLOCK("Terrain needs a stable full block that hides interior faces. Unsuitable block:");

        private final String message;

        Code(String message) {
            this.message = message;
        }

        public String getMessage() {
            return message;
        }
    }
}
