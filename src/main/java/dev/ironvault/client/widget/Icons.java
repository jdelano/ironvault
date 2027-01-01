package dev.ironvault.client.widget;

/**
 * Pixel icons for tool buttons ('#' = pixel), sized for the 18x18 terminal toolbar buttons.
 * Drawn in the button's icon colour, so they suit both themes.
 */
public final class Icons {
    private Icons() {
    }

    /** Sort by amount: a rising bar chart. */
    public static final String[] SORT_COUNT = {
            ".......##",
            ".......##",
            "....##.##",
            "....##.##",
            ".##.##.##",
            ".##.##.##",
            ".##.##.##",
            "#########"};
    /** Sort by name: "AZ". */
    public static final String[] SORT_NAME = {
            "..#...#####",
            ".#.#......#",
            "#...#....#.",
            "#...#...#..",
            "#####..#...",
            "#...#.#....",
            "#...#.#####"};
    /** Sort by mod: "@", as in the search syntax. */
    public static final String[] SORT_MOD = {
            ".#####.",
            "#.....#",
            "#.###.#",
            "#.#.#.#",
            "#.#.#.#",
            "#.####.",
            "#......",
            ".#####."};
    public static final String[] DESCENDING = {
            "..###..",
            "..###..",
            "..###..",
            "..###..",
            "#######",
            ".#####.",
            "..###..",
            "...#..."};
    public static final String[] ASCENDING = {
            "...#...",
            "..###..",
            ".#####.",
            "#######",
            "..###..",
            "..###..",
            "..###..",
            "..###.."};
    /** Window height: a vertical double arrow between bars. */
    public static final String[] HEIGHT = {
            "#######",
            "...#...",
            "..###..",
            ".#####.",
            "...#...",
            "...#...",
            "...#...",
            ".#####.",
            "..###..",
            "...#...",
            "#######"};
    /** Window width: a horizontal double arrow between bars. */
    public static final String[] WIDTH = {
            "#.........#",
            "#..#...#..#",
            "#.##...##.#",
            "###########",
            "#.##...##.#",
            "#..#...#..#",
            "#.........#"};
    /** Terminal filter, everything: four boxes. */
    public static final String[] SHOW_ALL = {
            "###.###",
            "###.###",
            "###.###",
            ".......",
            "###.###",
            "###.###",
            "###.###"};
    /** Terminal filter, craftable only: a hammer. */
    public static final String[] SHOW_CRAFTABLE = {
            ".#######.",
            ".#######.",
            "....##...",
            "....##...",
            "....##...",
            "....##...",
            "....##...",
            "....##...",
            "....##..."};
    /** Terminal filter, not craftable: the hammer crossed out. */
    public static final String[] SHOW_NOT_CRAFTABLE = {
            ".######.#",
            ".#####.#.",
            "....#.#..",
            ".....#...",
            "....#....",
            "...#.#...",
            "..#.##...",
            ".#..##...",
            "#...##..."};
    /** JEI search sync: two chasing arrows. */
    public static final String[] SYNC = {
            "..####.#.",
            ".#....##.",
            "#....###.",
            "#........",
            "#.......#",
            "........#",
            ".###....#",
            ".##....#.",
            ".#.####.."};
    /** Clear (search box, crafting grid). */
    public static final String[] CLEAR = {
            "#.....#",
            ".#...#.",
            "..#.#..",
            "...#...",
            "..#.#..",
            ".#...#.",
            "#.....#"};
    /** Processing amounts times 2, and divided by 2. */
    public static final String[] TIMES_2 = {
            "....###",
            "#.#...#",
            ".#..###",
            "#.#.#..",
            "....###"};
    public static final String[] DIVIDE_2 = {
            ".#..###",
            "......#",
            "###.###",
            "....#..",
            ".#..###"};
    public static final String[] TIMES_3 = {
            "....###",
            "#.#...#",
            ".#..###",
            "#.#...#",
            "....###"};
    public static final String[] DIVIDE_3 = {
            ".#..###",
            "......#",
            "###.###",
            "......#",
            ".#..###"};
    /** Swap two things: an arrow each way. */
    public static final String[] SWAP = {
            ".....#..",
            "########",
            ".....#..",
            "........",
            "..#.....",
            "########",
            "..#....."};
    public static final String[] CHECK = {
            "........#",
            ".......##",
            "#.....##.",
            "##...##..",
            ".##.##...",
            "..###....",
            "...#....."};
    /** Crafting pattern mode: a 3x3 grid. */
    public static final String[] MODE_CRAFTING = {
            "##.##.##",
            "##.##.##",
            "........",
            "##.##.##",
            "##.##.##",
            "........",
            "##.##.##",
            "##.##.##"};
    /** Processing pattern mode: a flame. */
    public static final String[] MODE_PROCESSING = {
            "...#...",
            "...##..",
            "..###..",
            ".####.#",
            ".######",
            "#######",
            "###.###",
            "##...##",
            ".#...#."};
    /** Stonecutting pattern mode: a saw blade. */
    public static final String[] MODE_STONECUTTING = {
            "...#.#...",
            "..#####..",
            ".##...##.",
            "##.....##",
            ".#..#..#.",
            "##.....##",
            ".##...##.",
            "..#####..",
            "...#.#..."};
    /** Smithing pattern mode: an anvil. */
    public static final String[] MODE_SMITHING = {
            "#########",
            ".#######.",
            "...###...",
            "...###...",
            "..#####..",
            ".#######."};
    /** Autocrafter working for the network's jobs: three linked boxes. */
    public static final String[] MODE_NETWORK = {
            "###...###",
            "#.#####.#",
            "###...###",
            ".#.....#.",
            "..#...#..",
            "...###...",
            "...#.#...",
            "...###..."};
    /** Autocrafter working on its own: in one side, out the other. */
    public static final String[] MODE_STANDALONE = {
            "..#####..",
            "..#...#..",
            "#.#.#.#.#",
            "###...###",
            "#.#.#.#.#",
            "..#...#..",
            "..#####.."};
    /** Disk Workbench modes: one disk into another; a disk emptied into the network; a disk filled from it. */
    public static final String[] IO_MOVE = {
            "##.....##",
            "##..#..##",
            "##.###.##",
            "##..#..##",
            "##.....##"};
    public static final String[] IO_EMPTY = {
            "##.......",
            "##..#....",
            "##.####.#",
            "##..#...#",
            "##.....##"};
    public static final String[] IO_FILL = {
            ".......##",
            "....#..##",
            "#.####.##",
            "#...#..##",
            "##.....##"};
    /** Reserve input slots: a padlock. */
    public static final String[] RESERVE = {
            "..###..",
            ".#...#.",
            ".#...#.",
            "#######",
            "###.###",
            "###.###",
            "#######"};
    /** Pattern tree: one box branching into three. */
    public static final String[] TREE = {
            "...###...",
            "...#.#...",
            "...###...",
            "....#....",
            ".#######.",
            ".#.....#.",
            "###...###",
            "#.#...#.#",
            "###...###"};
    /** Encode and upload: an arrow up out of a tray. */
    public static final String[] UPLOAD = {
            "....#....",
            "...###...",
            "..#.#.#..",
            "....#....",
            "....#....",
            "#.......#",
            "#.......#",
            "#########"};
    /** Faces: a block with an arrow into one of its sides. */
    public static final String[] FACES = {
            "...######",
            "..#....##",
            ".######.#",
            ".#....#.#",
            "##.##.#.#",
            ".#....##.",
            ".######.."};

    /** Add (a player to a list). */
    public static final String[] PLUS = {
            "...#...",
            "...#...",
            "...#...",
            "#######",
            "...#...",
            "...#...",
            "...#..."};

    /** Substitutes allowed: two arrows trading places. */
    public static final String[] SUBSTITUTES = {
            ".....#...",
            "......#..",
            "########.",
            "......#..",
            "...#.#...",
            "..#......",
            ".########",
            "..#......",
            "...#....."};

    /** Drawn over {@link #SUBSTITUTES} while substitutes are off: a slash through the arrows. */
    public static final String[] STRIKE = {
            "#........",
            ".#.......",
            "..#......",
            "...#.....",
            "....#....",
            ".....#...",
            "......#..",
            ".......#.",
            "........#"};

    /** Redstone ignored: a torch crossed out. */
    public static final String[] REDSTONE_IGNORE = {
            "#.......#",
            ".#.###.#.",
            "..#####..",
            "...###...",
            "...##....",
            "...#.#...",
            "..#.#.#..",
            ".#..#..#.",
            "#...#...#"};
    /** Works with a signal: a lit torch. */
    public static final String[] REDSTONE_HIGH = {
            "#...#...#",
            ".#.....#.",
            "...###...",
            "#..###..#",
            "...###...",
            "....#....",
            "....#....",
            "....#....",
            "....#...."};
    /** Works without a signal: an unlit torch. */
    public static final String[] REDSTONE_LOW = {
            ".........",
            ".........",
            "...###...",
            "...#.#...",
            "...###...",
            "....#....",
            "....#....",
            "....#....",
            "....#...."};
    /** Magnet Card off: a plain horseshoe magnet. */
    public static final String[] MAGNET_OFF = {
            "##.....##",
            "##.....##",
            "##.....##",
            "##.....##",
            "##.....##",
            ".##...##.",
            "..#####..",
            "...###..."};
    /** Magnet Card pulling into the inventory: the magnet with sparks over its poles. */
    public static final String[] MAGNET_INVENTORY = {
            "#.#...#.#",
            ".........",
            "##.....##",
            "##.....##",
            "##.....##",
            "##.....##",
            ".##...##.",
            "..#####..",
            "...###..."};
    /** Magnet Card pulling into the network: the magnet with sparks and a storage cell beside it. */
    public static final String[] MAGNET_NETWORK = {
            "#.#...#.#....",
            ".............",
            "##.....##....",
            "##.....##.###",
            "##.....##.#.#",
            "##.....##.###",
            ".##...##.....",
            "..#####......",
            "...###......."};
    /** Auto-stock list: an arrow down into a tray. */
    public static final String[] AUTO_STOCK = {
            "....#....",
            "....#....",
            "..#####..",
            "...###...",
            "....#....",
            "#.......#",
            "#.......#",
            "#########"};
    /** Once per pulse: one square pulse. */
    public static final String[] REDSTONE_PULSE = {
            "...###...",
            "...#.#...",
            "...#.#...",
            "...#.#...",
            "####.####"};
}
