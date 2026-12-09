package com.diplomastudyhub.core.util

import com.diplomastudyhub.core.model.StateType

/**
 * Authoritative India academic catalog seed data used exclusively by Super Admin
 * to initialize Firestore collections (all 28 States + 8 Union Territories,
 * major Indian Diploma Education Boards, polytechnic branches, 6 semesters,
 * and foundational diploma subjects).
 */
object IndiaAcademicCatalogSeed {

    data class StateSeed(val id: String, val name: String, val code: String, val type: StateType)
    data class BoardSeed(val id: String, val name: String, val shortCode: String, val stateId: String, val websiteUrl: String)
    data class CollegeSeed(val id: String, val name: String, val code: String, val stateId: String, val boardId: String, val city: String)
    data class BranchSeed(val id: String, val name: String, val shortCode: String, val description: String, val totalSemesters: Int = 6)
    data class SubjectSeed(val id: String, val name: String, val code: String, val branchId: String, val semester: Int, val boardId: String = "")

    val allStatesAndUTs: List<StateSeed> = listOf(
        // 28 States
        StateSeed("andhra_pradesh", "Andhra Pradesh", "AP", StateType.STATE),
        StateSeed("arunachal_pradesh", "Arunachal Pradesh", "AR", StateType.STATE),
        StateSeed("assam", "Assam", "AS", StateType.STATE),
        StateSeed("bihar", "Bihar", "BR", StateType.STATE),
        StateSeed("chhattisgarh", "Chhattisgarh", "CG", StateType.STATE),
        StateSeed("goa", "Goa", "GA", StateType.STATE),
        StateSeed("gujarat", "Gujarat", "GJ", StateType.STATE),
        StateSeed("haryana", "Haryana", "HR", StateType.STATE),
        StateSeed("himachal_pradesh", "Himachal Pradesh", "HP", StateType.STATE),
        StateSeed("jharkhand", "Jharkhand", "JH", StateType.STATE),
        StateSeed("karnataka", "Karnataka", "KA", StateType.STATE),
        StateSeed("kerala", "Kerala", "KL", StateType.STATE),
        StateSeed("madhya_pradesh", "Madhya Pradesh", "MP", StateType.STATE),
        StateSeed("maharashtra", "Maharashtra", "MH", StateType.STATE),
        StateSeed("manipur", "Manipur", "MN", StateType.STATE),
        StateSeed("meghalaya", "Meghalaya", "ML", StateType.STATE),
        StateSeed("mizoram", "Mizoram", "MZ", StateType.STATE),
        StateSeed("nagaland", "Nagaland", "NL", StateType.STATE),
        StateSeed("odisha", "Odisha", "OD", StateType.STATE),
        StateSeed("punjab", "Punjab", "PB", StateType.STATE),
        StateSeed("rajasthan", "Rajasthan", "RJ", StateType.STATE),
        StateSeed("sikkim", "Sikkim", "SK", StateType.STATE),
        StateSeed("tamil_nadu", "Tamil Nadu", "TN", StateType.STATE),
        StateSeed("telangana", "Telangana", "TS", StateType.STATE),
        StateSeed("tripura", "Tripura", "TR", StateType.STATE),
        StateSeed("uttar_pradesh", "Uttar Pradesh", "UP", StateType.STATE),
        StateSeed("uttarakhand", "Uttarakhand", "UK", StateType.STATE),
        StateSeed("west_bengal", "West Bengal", "WB", StateType.STATE),
        // 8 Union Territories
        StateSeed("andaman_nicobar", "Andaman and Nicobar Islands", "AN", StateType.UNION_TERRITORY),
        StateSeed("chandigarh", "Chandigarh", "CH", StateType.UNION_TERRITORY),
        StateSeed("dadra_nagar_haveli_daman_diu", "Dadra & Nagar Haveli and Daman & Diu", "DN", StateType.UNION_TERRITORY),
        StateSeed("delhi", "Delhi (NCT)", "DL", StateType.UNION_TERRITORY),
        StateSeed("jammu_kashmir", "Jammu and Kashmir", "JK", StateType.UNION_TERRITORY),
        StateSeed("ladakh", "Ladakh", "LA", StateType.UNION_TERRITORY),
        StateSeed("lakshadweep", "Lakshadweep", "LD", StateType.UNION_TERRITORY),
        StateSeed("puducherry", "Puducherry", "PY", StateType.UNION_TERRITORY),
    )

    val initialBoards: List<BoardSeed> = listOf(
        BoardSeed("msbte", "Maharashtra State Board of Technical Education", "MSBTE", "maharashtra", "https://msbte.org.in"),
        BoardSeed("bteup", "Board of Technical Education Uttar Pradesh", "BTEUP", "uttar_pradesh", "https://bteup.ac.in"),
        BoardSeed("dote_tn", "Directorate of Technical Education Tamil Nadu", "DOTE", "tamil_nadu", "https://dte.tn.gov.in"),
        BoardSeed("dte_ka", "Department of Technical Education Karnataka", "DTE-KA", "karnataka", "https://dtek.karnataka.gov.in"),
        BoardSeed("gtu", "Gujarat Technological University (Diploma)", "GTU", "gujarat", "https://www.gtu.ac.in"),
        BoardSeed("sbtet_ap", "State Board of Technical Education & Training AP", "SBTET-AP", "andhra_pradesh", "https://sbtetap.gov.in"),
        BoardSeed("sbtet_ts", "State Board of Technical Education & Training Telangana", "SBTET-TS", "telangana", "https://sbtet.telangana.gov.in"),
        BoardSeed("sctevt", "State Council for Technical Education & Vocational Training Odisha", "SCTEVT", "odisha", "https://sctevtodisha.nic.in"),
        BoardSeed("wbscte", "West Bengal State Council of Technical Education", "WBSCTE", "west_bengal", "https://webscte.co.in"),
        BoardSeed("hsbte", "Haryana State Board of Technical Education", "HSBTE", "haryana", "https://hsbte.org.in"),
        BoardSeed("psbte", "Punjab State Board of Technical Education", "PSBTE", "punjab", "https://punjabteched.com"),
        BoardSeed("bter", "Board of Technical Education Rajasthan", "BTER", "rajasthan", "https://techedu.rajasthan.gov.in"),
        BoardSeed("sbte_bihar", "State Board of Technical Education Bihar", "SBTE-BR", "bihar", "https://sbte.bihar.gov.in"),
        BoardSeed("sbte_kerala", "State Board of Technical Education Kerala", "SBTE-KL", "kerala", "https://sbte.kerala.gov.in"),
        BoardSeed("rgpv_mp", "Rajiv Gandhi Proudyogiki Vishwavidyalaya Diploma Wing", "RGPV", "madhya_pradesh", "https://www.rgpvdiploma.in"),
        BoardSeed("bte_delhi", "Board of Technical Education Delhi", "BTE-DL", "delhi", "https://bte.delhigovt.nic.in"),
    )

    val initialColleges: List<CollegeSeed> = listOf(
        CollegeSeed("gp_mumbai", "Government Polytechnic, Mumbai", "GP-MUM-001", "maharashtra", "msbte", "Mumbai"),
        CollegeSeed("gp_pune", "Government Polytechnic, Pune", "GP-PUN-002", "maharashtra", "msbte", "Pune"),
        CollegeSeed("gp_lucknow", "Government Polytechnic, Lucknow", "GP-LKO-001", "uttar_pradesh", "bteup", "Lucknow"),
        CollegeSeed("cpt_chennai", "Central Polytechnic College, Chennai", "CPT-CHN-001", "tamil_nadu", "dote_tn", "Chennai"),
        CollegeSeed("sj_poly_blr", "Sri Jayachamarajendra Government Polytechnic", "SJP-BLR-001", "karnataka", "dte_ka", "Bengaluru"),
        CollegeSeed("gp_ahmedabad", "Government Polytechnic, Ahmedabad", "GP-AMD-001", "gujarat", "gtu", "Ahmedabad"),
        CollegeSeed("pusa_delhi", "Pusa Institute of Technology", "PIT-DEL-001", "delhi", "bte_delhi", "New Delhi"),
        CollegeSeed("gp_hyderabad", "Government Polytechnic, Masab Tank", "GP-HYD-001", "telangana", "sbtet_ts", "Hyderabad"),
    )

    val initialBranches: List<BranchSeed> = listOf(
        BranchSeed("cse", "Computer Science Engineering", "CSE", "Software engineering, algorithms, networking, OS, and databases"),
        BranchSeed("ce", "Computer Engineering", "CE", "Computer architecture, programming, embedded systems, and web technologies"),
        BranchSeed("ece", "Electronics & Communication Engineering", "ECE", "Digital electronics, microcontrollers, VLSI, and signal processing"),
        BranchSeed("eee", "Electrical & Electronics Engineering", "EEE", "Power systems, electrical machines, control systems, and power electronics"),
        BranchSeed("mech", "Mechanical Engineering", "ME", "Thermodynamics, CAD/CAM, manufacturing, strength of materials, and fluid mechanics"),
        BranchSeed("civil", "Civil Engineering", "CIV", "Structural engineering, surveying, concrete technology, and geotechnical design"),
        BranchSeed("auto", "Automobile Engineering", "AUTO", "IC engines, vehicle dynamics, EV powertrains, and chassis design"),
        BranchSeed("chem", "Chemical Engineering", "CHEM", "Process calculations, mass transfer, heat transfer, and industrial chemistry"),
        BranchSeed("mining", "Mining Engineering", "MIN", "Mine surveying, rock mechanics, mineral processing, and mine safety"),
        BranchSeed("other", "Other Technical Branches", "OTH", "Instrumentation, Metallurgy, Textile, Agriculture & Interdisciplinary Diplomas"),
    )

    val initialSubjects: List<SubjectSeed> = listOf(
        SubjectSeed("math101", "Applied Mathematics I", "BS101", "cse", 1),
        SubjectSeed("phy102", "Applied Physics", "BS102", "cse", 1),
        SubjectSeed("cprog201", "Programming in C", "CS201", "cse", 2),
        SubjectSeed("dld202", "Digital Logic Design", "CS202", "cse", 2),
        SubjectSeed("ds301", "Data Structures Using C", "CS301", "cse", 3),
        SubjectSeed("dbms302", "Database Management Systems", "CS302", "cse", 3),
        SubjectSeed("oop303", "Object Oriented Programming", "CS303", "cse", 3),
        SubjectSeed("os401", "Operating Systems", "CS401", "cse", 4),
        SubjectSeed("cn402", "Computer Networks", "CS402", "cse", 4),
        SubjectSeed("java403", "Java Programming", "CS403", "cse", 4),
        SubjectSeed("android501", "Mobile Application Development", "CS501", "cse", 5),
        SubjectSeed("se502", "Software Engineering", "CS502", "cse", 5),
        SubjectSeed("cloud601", "Cloud Computing & Security", "CS601", "cse", 6),
        SubjectSeed("ece301", "Analog & Digital Electronics", "EC301", "ece", 3),
        SubjectSeed("ece401", "Microcontrollers & Interfacing", "EC401", "ece", 4),
        SubjectSeed("eee301", "Electrical Machines I", "EE301", "eee", 3),
        SubjectSeed("mech301", "Strength of Materials", "ME301", "mech", 3),
        SubjectSeed("mech401", "Thermal Engineering", "ME401", "mech", 4),
        SubjectSeed("civil301", "Surveying & Geomatics", "CV301", "civil", 3),
        SubjectSeed("civil401", "Concrete Technology", "CV401", "civil", 4),
    )
}
