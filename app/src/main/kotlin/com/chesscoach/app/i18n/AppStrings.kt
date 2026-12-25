package com.chesscoach.app.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.chesscoach.core.bot.BotStyle
import com.chesscoach.core.data.settings.AppLanguage
import com.chesscoach.core.data.settings.PieceSetId
import com.chesscoach.core.review.GamePhase
import com.chesscoach.core.review.MoveQuality

data class AppStrings(
    val language: AppLanguage,
    val appName: String,
    // Nav
    val navPlay: String,
    val navLearn: String,
    val navPuzzles: String,
    val navAnalyze: String,
    val navHistory: String,
    val settings: String,
    // Play
    val newGame: String,
    val vsBot: String,
    val twoPlayers: String,
    val chess960: String,
    val botElo: String,
    val botStyle: String,
    val playAs: String,
    val white: String,
    val black: String,
    val random: String,
    val timeControl: String,
    val casual: String,
    val customClock: String,
    val minutesLabel: String,
    val incrementSecLabel: String,
    val coachAids: String,
    val blunderAlert: String,
    val showEvalBar: String,
    val showArrows: String,
    val startGame: String,
    val switchControl: String,
    val switchControlTitle: String,
    val whiteControl: String,
    val blackControl: String,
    val human: String,
    val ai: String,
    val hint: String,
    val undo: String,
    val flip: String,
    val resign: String,
    val coachReview: String,
    val analyzeNow: String,
    val takeBack: String,
    val keepMove: String,
    val blunderDetectedTitle: String,
    val mistakeDetectedTitle: String,
    val gameOver: String,
    val checkmate: String,
    val stalemate: String,
    val draw: String,
    val thinking: String,
    val syncBoardHint: String,
    val moveStrength: String,
    // Learn
    val tabLessons: String,
    val tabOpenings: String,
    val tabTrapsFsrs: String,
    val openingGuides: String,
    val ecoExplorer: String,
    val searchOpeningHint: String,
    val addToFsrs: String,
    val addedToFsrs: String,
    val alternatives: String,
    val mainLine: String,
    val personalStats: String,
    val wins: String,
    val draws: String,
    val losses: String,
    val noGamesYet: String,
    val trapLine: String,
    val refutationLine: String,
    val fsrsDueToday: String,
    val fsrsMastered: String,
    val startReview: String,
    val noCardsDue: String,
    val fsrsAgain: String,
    val fsrsHard: String,
    val fsrsGood: String,
    val fsrsEasy: String,
    val daysUnit: String,
    val completed: String,
    val reset: String,
    val nextExercise: String,
    val correctMove: String,
    val tryAgain: String,
    val prev: String,
    val next: String,
    val sourceOpening: String,
    val sourceTrap: String,
    val sourceGameMistake: String,
    val sourcePuzzleMiss: String,
    // Puzzles
    val puzzleElo: String,
    val streak: String,
    val filter: String,
    val allMotifs: String,
    val eloRange: String,
    val applyFilter: String,
    val nextPuzzle: String,
    val saveToFsrs: String,
    val savedToFsrs: String,
    val puzzleSolved: String,
    val puzzleFailed: String,
    val loadingPuzzles: String,
    val noPuzzlesMatch: String,
    val yourTurn: String,
    // Analyze & Review & Tools
    val modeLiveAnalysis: String,
    val modeCoachReview: String,
    val modeTools: String,
    val toolBoardEditor: String,
    val toolEngineMatch: String,
    val toolImport: String,
    val depth: String,
    val threads: String,
    val hashMb: String,
    val multiPv: String,
    val runningReview: String,
    val runCoachReview: String,
    val resumeReview: String,
    val accuracy: String,
    val estElo: String,
    val keyMoments: String,
    val whyBlunder: String,
    val retryMistakes: String,
    val continueVsAi: String,
    val promoteVariation: String,
    val deleteVariation: String,
    val bestMoveLabel: String,
    val refutationLabel: String,
    val close: String,
    val allMistakesCleared: String,
    // Board editor
    val clearBoard: String,
    val standardSetup: String,
    val sideToMove: String,
    val castlingRights: String,
    val copyFen: String,
    val pasteFen: String,
    val invalidFen: String,
    val searchFenHistory: String,
    val erase: String,
    // Engine match
    val engineWhite: String,
    val engineBlack: String,
    val startMatch: String,
    val pauseMatch: String,
    val takeOver: String,
    // Import
    val importChessCom: String,
    val importLichess: String,
    val importPgn: String,
    val username: String,
    val fetchGames: String,
    val pickPgnFile: String,
    val pastePgnHint: String,
    val importSuccess: String,
    val errOffline: String,
    val errNotFound: String,
    val errRateLimited: String,
    val errParse: String,
    val errNetwork: String,
    // History
    val searchHistoryHint: String,
    val searchByFen: String,
    val exportPgn: String,
    val delete: String,
    val matchedPly: String,
    val clearFilter: String,
    val copied: String,
    // Settings
    val languageLabel: String,
    val themeMode: String,
    val themeDark: String,
    val themeLight: String,
    val themeSystem: String,
    val boardTheme: String,
    val pieceSet: String,
    val sound: String,
    val haptics: String,
    val engineDefaults: String,
    val chessnutExperimental: String,
    val chessnutNotice: String,
    val scanBoards: String,
    val stopScan: String,
    val disconnect: String,
    val battery: String,
    val aboutLicenses: String,
    val licenseNotice: String,
    val cancel: String,
    val confirm: String,
    val ok: String,
    val done: String,
    val plyLabel: String,
    val engineOff: String,
    val save: String,
    // Guides, Onboarding & UX polish
    val help: String,
    val userGuide: String,
    val replayOnboarding: String,
    val symbolGuide: String,
    val symbolGuideShort: String,
    val aiCoachSuggestions: String,
    val aiReady: String,
    val aiAnalyzing: String,
    val aiPaused: String,
    val tapMoveToPreview: String,
    val tapOrDragToStart: String,
    val skip: String,
    val startPlaying: String,
    val back: String,
    val helpAndGuides: String,
    // v1.2.0 polish
    val editorDragHint: String,
    val loadActiveGame: String,
    val loadAndReviewActiveGame: String,
    val openFromHistory: String,
    val noGameLoadedForReview: String,
    val coachShort: String,
    val evalShort: String,
    val alertShort: String,
    val arrowsShort: String,
    val playVsAiSubtitle: String,
    val twoPlayersSubtitle: String,
    val chess960Desc: String,
    val startMatchNow: String,
    val casualSubtitle: String,
    val tapPieceOrDragHint: String,
    // v1.2.1 review side filter
    val youLabel: String,
    val bothSides: String,
    val reviewSideLabel: String,
    val noKeyMomentsForSide: String,
    val moveNumberLabel: String
) {
    fun eloTierLabel(elo: Int): String = when (language) {
        AppLanguage.VI -> when {
            elo < 800 -> "Tập sự"
            elo < 1200 -> "Cơ bản"
            elo < 1600 -> "Trung bình"
            elo < 2000 -> "Khá giỏi"
            elo < 2400 -> "Cao thủ"
            else -> "Kiện tướng"
        }
        AppLanguage.EN -> when {
            elo < 800 -> "Beginner"
            elo < 1200 -> "Novice"
            elo < 1600 -> "Intermediate"
            elo < 2000 -> "Advanced"
            elo < 2400 -> "Expert"
            else -> "Master"
        }
    }
    fun botStyleLabel(style: BotStyle): String = when (language) {
        AppLanguage.VI -> when (style) {
            BotStyle.ATTACKING -> "Tấn công"
            BotStyle.DEFENSIVE -> "Phòng thủ"
            BotStyle.NATURAL -> "Tự nhiên"
            BotStyle.POSITIONAL -> "Thế trận"
        }
        AppLanguage.EN -> when (style) {
            BotStyle.ATTACKING -> "Attacking"
            BotStyle.DEFENSIVE -> "Defensive"
            BotStyle.NATURAL -> "Natural"
            BotStyle.POSITIONAL -> "Positional"
        }
    }

    fun moveQualityLabel(q: MoveQuality): String = when (language) {
        AppLanguage.VI -> when (q) {
            MoveQuality.BOOK -> "Lý thuyết"
            MoveQuality.BRILLIANT -> "Tuyệt vời"
            MoveQuality.GREAT -> "Hay"
            MoveQuality.BEST -> "Tốt nhất"
            MoveQuality.EXCELLENT -> "Xuất sắc"
            MoveQuality.GOOD -> "Tốt"
            MoveQuality.INACCURACY -> "Không chính xác"
            MoveQuality.MISTAKE -> "Sai lầm"
            MoveQuality.MISS -> "Bỏ lỡ"
            MoveQuality.BLUNDER -> "Sai lầm lớn"
        }
        AppLanguage.EN -> when (q) {
            MoveQuality.BOOK -> "Book"
            MoveQuality.BRILLIANT -> "Brilliant"
            MoveQuality.GREAT -> "Great"
            MoveQuality.BEST -> "Best"
            MoveQuality.EXCELLENT -> "Excellent"
            MoveQuality.GOOD -> "Good"
            MoveQuality.INACCURACY -> "Inaccuracy"
            MoveQuality.MISTAKE -> "Mistake"
            MoveQuality.MISS -> "Miss"
            MoveQuality.BLUNDER -> "Blunder"
        }
    }

    fun moveQualityDesc(q: MoveQuality): String = when (language) {
        AppLanguage.VI -> when (q) {
            MoveQuality.BRILLIANT -> "Nước đi hy sinh táo bạo và rất sâu sắc, khó tìm thấy ngay cả với người chơi giỏi."
            MoveQuality.GREAT -> "Nước đi duy nhất giữ lợi thế hoặc lật ngược thế cờ trong tình huống khó."
            MoveQuality.BEST -> "Nước đi mạnh nhất theo phân tích ở thế cờ hiện tại."
            MoveQuality.EXCELLENT -> "Nước đi rất mạnh, gần như tương đương với phương án tối ưu."
            MoveQuality.GOOD -> "Nước đi ổn định, giữ vững thế trận mà không mắc lỗi đáng kể."
            MoveQuality.BOOK -> "Nước đi thuộc lý thuyết khai cuộc kinh điển đã được kiểm chứng."
            MoveQuality.INACCURACY -> "Nước đi hơi yếu, làm giảm nhẹ lợi thế hoặc tạo cơ hội nhỏ cho đối thủ."
            MoveQuality.MISTAKE -> "Nước đi sai khá rõ, khiến bạn mất ưu thế đáng kể hoặc rơi vào thế khó."
            MoveQuality.MISS -> "Bỏ lỡ cơ hội chiến thuật lớn hoặc đòn thắng rõ ràng ngay trước mắt."
            MoveQuality.BLUNDER -> "Sai lầm nghiêm trọng có thể làm mất quân lớn, dính chiếu hết hoặc thua ván cờ."
        }
        AppLanguage.EN -> when (q) {
            MoveQuality.BRILLIANT -> "A bold, hard-to-find sacrifice that maintains or wins a big advantage."
            MoveQuality.GREAT -> "The only critical move that saves the game or seizes a decisive edge."
            MoveQuality.BEST -> "The strongest available move in this position."
            MoveQuality.EXCELLENT -> "A very strong move, nearly equal to the top choice."
            MoveQuality.GOOD -> "A solid move that keeps your position healthy."
            MoveQuality.BOOK -> "A standard theoretical opening move."
            MoveQuality.INACCURACY -> "A slightly imprecise move that slips away a small edge."
            MoveQuality.MISTAKE -> "A clear error that hands significant advantage to your opponent."
            MoveQuality.MISS -> "Missed a major tactical shot or winning opportunity."
            MoveQuality.BLUNDER -> "A severe mistake that drops heavy material, allows mate, or loses the game."
        }
    }

    fun pieceSetLabel(id: PieceSetId): String = when (language) {
        AppLanguage.VI -> when (id) {
            PieceSetId.CLASSIC -> "Cổ điển"
            PieceSetId.NEO -> "Hiện đại"
            PieceSetId.HIGH_CONTRAST -> "Tương phản cao"
        }
        AppLanguage.EN -> when (id) {
            PieceSetId.CLASSIC -> "Classic"
            PieceSetId.NEO -> "Modern"
            PieceSetId.HIGH_CONTRAST -> "High Contrast"
        }
    }

    fun pieceSetSubtitle(id: PieceSetId): String = when (language) {
        AppLanguage.VI -> when (id) {
            PieceSetId.CLASSIC -> "Staunton gỗ & ngà"
            PieceSetId.NEO -> "Phẳng tối giản"
            PieceSetId.HIGH_CONTRAST -> "Viền đậm dễ nhìn"
        }
        AppLanguage.EN -> when (id) {
            PieceSetId.CLASSIC -> "Carved Staunton"
            PieceSetId.NEO -> "Minimalist Flat"
            PieceSetId.HIGH_CONTRAST -> "Bold Tournament"
        }
    }

    fun phaseLabel(p: GamePhase): String = when (language) {
        AppLanguage.VI -> when (p) {
            GamePhase.OPENING -> "Khai cuộc"
            GamePhase.MIDDLEGAME -> "Trung cuộc"
            GamePhase.ENDGAME -> "Tàn cuộc"
        }
        AppLanguage.EN -> when (p) {
            GamePhase.OPENING -> "Opening"
            GamePhase.MIDDLEGAME -> "Middlegame"
            GamePhase.ENDGAME -> "Endgame"
        }
    }
}

val VietnameseStrings = AppStrings(
    language = AppLanguage.VI,
    appName = "ChessCoach",
    navPlay = "Chơi",
    navLearn = "Học",
    navPuzzles = "Chiến thuật",
    navAnalyze = "Phân tích",
    navHistory = "Lịch sử",
    settings = "Cài đặt",
    newGame = "Ván mới",
    vsBot = "Đấu AI",
    twoPlayers = "2 người",
    chess960 = "Chess960",
    botElo = "Elo Bot",
    botStyle = "Phong cách",
    playAs = "Cầm quân",
    white = "Trắng",
    black = "Đen",
    random = "Ngẫu nhiên",
    timeControl = "Đồng hồ",
    casual = "Thoải mái",
    customClock = "Tùy chỉnh",
    minutesLabel = "Phút",
    incrementSecLabel = "+Giây",
    coachAids = "Trợ lý HLV",
    blunderAlert = "Cảnh báo sai lầm",
    showEvalBar = "Thanh đánh giá",
    showArrows = "Mũi tên gợi ý",
    startGame = "Bắt đầu",
    switchControl = "Đổi quyền",
    switchControlTitle = "Chuyển quyền điều khiển giữa ván",
    whiteControl = "Quân Trắng",
    blackControl = "Quân Đen",
    human = "Người",
    ai = "AI",
    hint = "Gợi ý",
    undo = "Đi lại",
    flip = "Xoay",
    resign = "Đầu hàng",
    coachReview = "Xem lại như HLV",
    analyzeNow = "Phân tích ngay",
    takeBack = "Đi lại ngay",
    keepMove = "Giữ nước đi",
    blunderDetectedTitle = "Cảnh báo: Sai lầm nghiêm trọng!",
    mistakeDetectedTitle = "Cảnh báo: Nước đi sai lầm",
    gameOver = "Kết thúc ván cờ",
    checkmate = "Chiếu hết",
    stalemate = "Hòa cờ (Hết nước)",
    draw = "Hòa cờ",
    thinking = "Đang tính...",
    syncBoardHint = "Bàn cờ Chessnut lệch vị trí — đặt quân theo đèn LED",
    moveStrength = "Độ mạnh",
    tabLessons = "Bài học",
    tabOpenings = "Khai cuộc",
    tabTrapsFsrs = "Bẫy & FSRS",
    openingGuides = "Hướng dẫn Khai cuộc",
    ecoExplorer = "Kho ECO",
    searchOpeningHint = "Tìm khai cuộc hoặc mã ECO...",
    addToFsrs = "Thêm ôn FSRS",
    addedToFsrs = "Đã thêm vào FSRS",
    alternatives = "Biến thay thế",
    mainLine = "Biến chính",
    personalStats = "Thống kê của bạn",
    wins = "Thắng",
    draws = "Hòa",
    losses = "Thua",
    noGamesYet = "Chưa có ván đấu ở thế cờ này",
    trapLine = "Biến bẫy",
    refutationLine = "Cách hóa giải",
    fsrsDueToday = "Cần ôn hôm nay",
    fsrsMastered = "Đã thuần thục",
    startReview = "Bắt đầu ôn tập",
    noCardsDue = "Hôm nay bạn đã ôn xong tất cả thẻ!",
    fsrsAgain = "Lại",
    fsrsHard = "Khó",
    fsrsGood = "Tốt",
    fsrsEasy = "Dễ",
    daysUnit = "ngày",
    completed = "Hoàn thành",
    reset = "Làm lại",
    nextExercise = "Bài tiếp",
    correctMove = "Chính xác!",
    tryAgain = "Chưa đúng, thử lại nhé!",
    prev = "Trước",
    next = "Sau",
    sourceOpening = "Khai cuộc",
    sourceTrap = "Bẫy",
    sourceGameMistake = "Lỗi ván cờ",
    sourcePuzzleMiss = "Bài tập sai",
    puzzleElo = "Elo giải bài",
    streak = "Chuỗi",
    filter = "Lọc",
    allMotifs = "Tất cả chủ đề",
    eloRange = "Khoảng Elo",
    applyFilter = "Áp dụng",
    nextPuzzle = "Bài tiếp theo",
    saveToFsrs = "Lưu ôn FSRS",
    savedToFsrs = "Đã lưu FSRS",
    puzzleSolved = "Tuyệt vời! Bạn đã giải đúng.",
    puzzleFailed = "Sai rồi — hãy thử tìm nước tốt hơn!",
    loadingPuzzles = "Đang chuẩn bị 50.000+ bài tập offline...",
    noPuzzlesMatch = "Không có bài tập khớp bộ lọc.",
    yourTurn = "Lượt bạn đi",
    modeLiveAnalysis = "Phân tích",
    modeCoachReview = "Đánh giá HLV",
    modeTools = "Công cụ",
    toolBoardEditor = "Chỉnh bàn cờ",
    toolEngineMatch = "Engine đấu Engine",
    toolImport = "Nhập ván",
    depth = "Độ sâu",
    threads = "Luồng CPU",
    hashMb = "Hash (MB)",
    multiPv = "Số biến",
    runningReview = "Đang phân tích ván cờ...",
    runCoachReview = "Chạy đánh giá HLV",
    resumeReview = "Tiếp tục đánh giá",
    accuracy = "Chính xác",
    estElo = "Elo ước tính",
    keyMoments = "Khoảnh khắc then chốt",
    whyBlunder = "Tại sao sai lầm?",
    retryMistakes = "Thử lại sai lầm",
    continueVsAi = "Chơi tiếp với AI",
    promoteVariation = "Đưa lên biến chính",
    deleteVariation = "Xóa nhánh",
    bestMoveLabel = "Nước tốt nhất",
    refutationLabel = "Đối thủ trừng phạt",
    close = "Đóng",
    allMistakesCleared = "Bạn đã sửa hết các sai lầm trong ván!",
    clearBoard = "Xóa sạch",
    standardSetup = "Mặc định",
    sideToMove = "Lượt đi",
    castlingRights = "Nhập thành",
    copyFen = "Chép FEN",
    pasteFen = "Dán FEN",
    invalidFen = "Thế cờ chưa hợp lệ",
    searchFenHistory = "Tìm FEN",
    erase = "Xóa ô",
    engineWhite = "Stockfish Trắng",
    engineBlack = "Stockfish Đen",
    startMatch = "Bắt đầu đấu",
    pauseMatch = "Tạm dừng",
    takeOver = "Cầm quân chơi tiếp",
    importChessCom = "Chess.com",
    importLichess = "Lichess",
    importPgn = "PGN",
    username = "Tên người dùng",
    fetchGames = "Tải ván cờ",
    pickPgnFile = "Chọn file .pgn",
    pastePgnHint = "Dán nội dung PGN vào đây...",
    importSuccess = "Đã nhập thành công",
    errOffline = "Không có kết nối mạng (app vẫn dùng offline bình thường).",
    errNotFound = "Không tìm thấy người chơi.",
    errRateLimited = "Bị giới hạn tốc độ, thử lại sau.",
    errParse = "Dữ liệu PGN không hợp lệ.",
    errNetwork = "Lỗi mạng khi tải ván cờ.",
    searchHistoryHint = "Tìm theo kỳ thủ, ECO, khai cuộc...",
    searchByFen = "Tìm theo FEN",
    exportPgn = "Xuất PGN",
    delete = "Xóa",
    matchedPly = "Khớp tại nước",
    clearFilter = "Xóa lọc",
    copied = "Đã sao chép",
    languageLabel = "Ngôn ngữ",
    themeMode = "Giao diện",
    themeDark = "Tối",
    themeLight = "Sáng",
    themeSystem = "Hệ thống",
    boardTheme = "Màu bàn cờ",
    pieceSet = "Bộ quân cờ",
    sound = "Âm thanh",
    haptics = "Phản hồi rung",
    engineDefaults = "Mặc định Stockfish 19",
    chessnutExperimental = "Bàn cờ điện tử Chessnut (Thử nghiệm)",
    chessnutNotice = "Kết nối BLE chuẩn Chessnut Air/Air+/Go/Pro. Chưa kiểm thử phần cứng vật lý tại máy chủ.",
    scanBoards = "Quét thiết bị BLE",
    stopScan = "Dừng quét",
    disconnect = "Ngắt kết nối",
    battery = "Pin",
    aboutLicenses = "Giới thiệu & Giấy phép",
    licenseNotice = "Miễn phí 100%, không quảng cáo, chạy ngoại tuyến hoàn toàn.\n\n• Stockfish 19 NNUE — GNU GPLv3 (chạy tiến trình độc lập)\n• Bài tập & ECO Lichess — CC0 1.0 Public Domain",
    cancel = "Hủy",
    confirm = "Xác nhận",
    ok = "OK",
    done = "Xong",
    plyLabel = "Nước",
    engineOff = "Stockfish chưa sẵn sàng",
    save = "Lưu",
    help = "Hướng dẫn",
    userGuide = "Hướng dẫn sử dụng",
    replayOnboarding = "Xem hướng dẫn người mới",
    symbolGuide = "Bảng chú giải ký hiệu",
    symbolGuideShort = "Ký hiệu (?)",
    aiCoachSuggestions = "Gợi ý từ HLV AI",
    aiReady = "Sẵn sàng",
    aiAnalyzing = "Đang phân tích...",
    aiPaused = "Đang tắt",
    tapMoveToPreview = "Chạm vào nước đi để thử trên bàn cờ",
    tapOrDragToStart = "Chạm hoặc kéo quân cờ để đi nước đầu tiên",
    skip = "Bỏ qua",
    startPlaying = "Bắt đầu chơi!",
    back = "Quay lại",
    helpAndGuides = "Trợ giúp & Hướng dẫn",
    editorDragHint = "Chạm quân dưới rồi chạm ô để thêm • Kéo quân trên bàn để dời • Kéo ra ngoài bàn để xóa",
    loadActiveGame = "Nạp ván đang chơi với AI",
    loadAndReviewActiveGame = "Nạp & Đánh giá ván đang chơi",
    openFromHistory = "Chọn ván từ Lịch sử",
    noGameLoadedForReview = "Chưa có ván cờ nào được nạp để HLV chấm điểm. Hãy nạp ván bạn đang đấu với AI hoặc chọn một ván từ Lịch sử.",
    coachShort = "HLV",
    evalShort = "Điểm",
    alertShort = "Cảnh báo",
    arrowsShort = "Mũi tên",
    playVsAiSubtitle = "AI như người thật • Elo 400–3000",
    twoPlayersSubtitle = "Chơi cùng bạn trên một máy",
    chess960Desc = "Xếp ngẫu nhiên hàng quân sau (Fischer Random)",
    startMatchNow = "Bắt đầu ván đấu",
    casualSubtitle = "Không giới hạn thời gian — thoải mái suy nghĩ",
    tapPieceOrDragHint = "Chạm hoặc kéo quân cờ để đi",
    youLabel = "Bạn",
    bothSides = "Cả hai",
    reviewSideLabel = "Đánh giá bên",
    noKeyMomentsForSide = "Không có sai lầm hay khoảnh khắc nổi bật nào cho bên này — bạn chơi rất chắc tay!",
    moveNumberLabel = "Nước"
)

val EnglishStrings = AppStrings(
    language = AppLanguage.EN,
    appName = "ChessCoach",
    navPlay = "Play",
    navLearn = "Learn",
    navPuzzles = "Puzzles",
    navAnalyze = "Analyze",
    navHistory = "History",
    settings = "Settings",
    newGame = "New Game",
    vsBot = "Vs Bot",
    twoPlayers = "2 Players",
    chess960 = "Chess960",
    botElo = "Bot Elo",
    botStyle = "Playstyle",
    playAs = "Play As",
    white = "White",
    black = "Black",
    random = "Random",
    timeControl = "Clock",
    casual = "Casual",
    customClock = "Custom",
    minutesLabel = "Min",
    incrementSecLabel = "+Sec",
    coachAids = "Coach Aids",
    blunderAlert = "Blunder Alert",
    showEvalBar = "Eval Bar",
    showArrows = "Coach Arrows",
    startGame = "Start Game",
    switchControl = "Switch",
    switchControlTitle = "Mid-Game Control Switch",
    whiteControl = "White",
    blackControl = "Black",
    human = "Human",
    ai = "AI",
    hint = "Hint",
    undo = "Undo",
    flip = "Flip",
    resign = "Resign",
    coachReview = "Coach Review",
    analyzeNow = "Analyze",
    takeBack = "Take Back",
    keepMove = "Keep Move",
    blunderDetectedTitle = "Warning: Blunder Detected!",
    mistakeDetectedTitle = "Warning: Mistake Detected",
    gameOver = "Game Over",
    checkmate = "Checkmate",
    stalemate = "Stalemate",
    draw = "Draw",
    thinking = "Thinking...",
    syncBoardHint = "Chessnut board out of sync — adjust pieces to lit LEDs",
    moveStrength = "Strength",
    tabLessons = "Lessons",
    tabOpenings = "Openings",
    tabTrapsFsrs = "Traps & FSRS",
    openingGuides = "Opening Guides",
    ecoExplorer = "ECO Explorer",
    searchOpeningHint = "Search opening or ECO code...",
    addToFsrs = "Add to FSRS",
    addedToFsrs = "Added to FSRS",
    alternatives = "Alternatives",
    mainLine = "Main Line",
    personalStats = "Your Games",
    wins = "Wins",
    draws = "Draws",
    losses = "Losses",
    noGamesYet = "No local games reached this position yet",
    trapLine = "Trap Line",
    refutationLine = "Refutation",
    fsrsDueToday = "Due Today",
    fsrsMastered = "Mastered",
    startReview = "Start Review",
    noCardsDue = "All caught up for today!",
    fsrsAgain = "Again",
    fsrsHard = "Hard",
    fsrsGood = "Good",
    fsrsEasy = "Easy",
    daysUnit = "d",
    completed = "Completed",
    reset = "Reset",
    nextExercise = "Next",
    correctMove = "Correct!",
    tryAgain = "Not quite — try again!",
    prev = "Prev",
    next = "Next",
    sourceOpening = "Opening",
    sourceTrap = "Trap",
    sourceGameMistake = "Game Mistake",
    sourcePuzzleMiss = "Missed Puzzle",
    puzzleElo = "Puzzle Elo",
    streak = "Streak",
    filter = "Filter",
    allMotifs = "All Motifs",
    eloRange = "Elo Range",
    applyFilter = "Apply",
    nextPuzzle = "Next Puzzle",
    saveToFsrs = "Save to FSRS",
    savedToFsrs = "Saved to FSRS",
    puzzleSolved = "Great job! Solved.",
    puzzleFailed = "Incorrect — find a stronger move!",
    loadingPuzzles = "Preparing 50,000+ offline puzzles...",
    noPuzzlesMatch = "No puzzles match your filter.",
    yourTurn = "Your turn",
    modeLiveAnalysis = "Analysis",
    modeCoachReview = "Coach Review",
    modeTools = "Tools",
    toolBoardEditor = "Board Editor",
    toolEngineMatch = "Engine vs Engine",
    toolImport = "Import",
    depth = "Depth",
    threads = "Threads",
    hashMb = "Hash (MB)",
    multiPv = "Lines",
    runningReview = "Reviewing game...",
    runCoachReview = "Run Coach Review",
    resumeReview = "Resume Review",
    accuracy = "Accuracy",
    estElo = "Est. Elo",
    keyMoments = "Key Moments",
    whyBlunder = "Why Blunder?",
    retryMistakes = "Retry Mistakes",
    continueVsAi = "Continue vs AI",
    promoteVariation = "Promote Line",
    deleteVariation = "Delete Line",
    bestMoveLabel = "Best Move",
    refutationLabel = "Refutation",
    close = "Close",
    allMistakesCleared = "All mistakes retried and cleared!",
    clearBoard = "Clear",
    standardSetup = "Starting",
    sideToMove = "Side to Move",
    castlingRights = "Castling",
    copyFen = "Copy FEN",
    pasteFen = "Paste FEN",
    invalidFen = "Invalid position",
    searchFenHistory = "Search FEN",
    erase = "Erase",
    engineWhite = "Stockfish White",
    engineBlack = "Stockfish Black",
    startMatch = "Start Match",
    pauseMatch = "Pause",
    takeOver = "Take Over",
    importChessCom = "Chess.com",
    importLichess = "Lichess",
    importPgn = "PGN",
    username = "Username",
    fetchGames = "Fetch Games",
    pickPgnFile = "Pick .pgn file",
    pastePgnHint = "Paste PGN text here...",
    importSuccess = "Imported successfully",
    errOffline = "No network connection (offline features remain available).",
    errNotFound = "Player not found.",
    errRateLimited = "Rate limited, please retry later.",
    errParse = "Invalid PGN or response format.",
    errNetwork = "Network error while fetching games.",
    searchHistoryHint = "Search player, ECO, opening...",
    searchByFen = "Search FEN",
    exportPgn = "Export PGN",
    delete = "Delete",
    matchedPly = "Matched ply",
    clearFilter = "Clear",
    copied = "Copied",
    languageLabel = "Language",
    themeMode = "Theme",
    themeDark = "Dark",
    themeLight = "Light",
    themeSystem = "System",
    boardTheme = "Board Colors",
    pieceSet = "Piece Set",
    sound = "Sound",
    haptics = "Haptics",
    engineDefaults = "Stockfish 19 Defaults",
    chessnutExperimental = "Chessnut Electronic Board (Experimental)",
    chessnutNotice = "BLE GATT support for Chessnut Air/Air+/Go/Pro. Not physically tested on VM hardware.",
    scanBoards = "Scan BLE Boards",
    stopScan = "Stop Scan",
    disconnect = "Disconnect",
    battery = "Battery",
    aboutLicenses = "About & Licenses",
    licenseNotice = "100% free, ad-free, offline-first.\n\n• Stockfish 19 NNUE — GNU GPLv3 (external process)\n• Lichess Puzzles & ECO — CC0 1.0 Public Domain",
    cancel = "Cancel",
    confirm = "Confirm",
    ok = "OK",
    done = "Done",
    plyLabel = "Ply",
    engineOff = "Stockfish unavailable",
    save = "Save",
    help = "Help",
    userGuide = "User Guide",
    replayOnboarding = "Replay Getting Started Guide",
    symbolGuide = "Move Symbol Legend",
    symbolGuideShort = "Symbols (?)",
    aiCoachSuggestions = "AI Coach Suggestions",
    aiReady = "Ready",
    aiAnalyzing = "Analyzing...",
    aiPaused = "Paused",
    tapMoveToPreview = "Tap any move to preview on the board",
    tapOrDragToStart = "Tap or drag a piece to make a move",
    skip = "Skip",
    startPlaying = "Start Playing!",
    back = "Back",
    helpAndGuides = "Help & Guides",
    editorDragHint = "Tap piece below then square to add • Drag on board to move • Drag off board to remove",
    loadActiveGame = "Load active AI game",
    loadAndReviewActiveGame = "Load & Review active game",
    openFromHistory = "Pick from History",
    noGameLoadedForReview = "No game loaded to review yet. Load your active AI game or choose one from History.",
    coachShort = "Coach",
    evalShort = "Eval",
    alertShort = "Alerts",
    arrowsShort = "Arrows",
    playVsAiSubtitle = "Human-like AI • Elo 400–3000",
    twoPlayersSubtitle = "Pass & play on one device",
    chess960Desc = "Randomized back rank (Fischer Random)",
    startMatchNow = "Start Match",
    casualSubtitle = "Untimed — take your time to think",
    tapPieceOrDragHint = "Tap or drag a piece to move",
    youLabel = "You",
    bothSides = "Both",
    reviewSideLabel = "Review side",
    noKeyMomentsForSide = "No mistakes or major moments for this side — solid play!",
    moveNumberLabel = "Move"
)

fun stringsFor(language: AppLanguage): AppStrings =
    if (language == AppLanguage.VI) VietnameseStrings else EnglishStrings

val LocalStrings = staticCompositionLocalOf { VietnameseStrings }
