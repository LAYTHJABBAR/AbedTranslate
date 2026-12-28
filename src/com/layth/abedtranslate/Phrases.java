package com.layth.abedtranslate;

/**
 * Built-in offline travel phrasebook. Columns follow Lang indexes:
 * ar(Iraqi), en, es, fr, tr, zh, ja, ko. No network needed.
 */
public final class Phrases {
    public static final String[] CATEGORIES = {
            "تحيات", "مطار وسفر", "فندق", "تكسي واتجاهات",
            "مطعم", "تسوق وأسعار", "طوارئ ومساعدة", "أرقام وكلمات"};

    /** category index per phrase row */
    public static final int[] CAT = {
            0,0,0,0,0,0,0,
            1,1,1,1,1,1,
            2,2,2,2,2,2,
            3,3,3,3,3,3,
            4,4,4,4,4,4,
            5,5,5,5,5,
            6,6,6,6,6,6,
            7,7,7,7,7,7};

    public static final String[][] ROWS = {
        // تحيات
        {"مرحباً", "Hello", "Hola", "Bonjour", "Merhaba", "你好", "こんにちは", "안녕하세요"},
        {"شلونك؟", "How are you?", "¿Cómo estás?", "Comment allez-vous ?", "Nasılsın?", "你好吗？", "お元気ですか？", "어떻게 지내세요?"},
        {"أنا بخير، شكراً", "I'm fine, thank you", "Estoy bien, gracias", "Je vais bien, merci", "İyiyim, teşekkürler", "我很好，谢谢", "元気です、ありがとう", "잘 지내요, 감사합니다"},
        {"شكراً جزيلاً", "Thank you very much", "Muchas gracias", "Merci beaucoup", "Çok teşekkür ederim", "非常感谢", "ありがとうございます", "대단히 감사합니다"},
        {"عفواً", "Excuse me", "Perdón", "Excusez-moi", "Affedersiniz", "打扰一下", "すみません", "실례합니다"},
        {"آسف", "Sorry", "Lo siento", "Désolé", "Özür dilerim", "对不起", "ごめんなさい", "죄송합니다"},
        {"مع السلامة", "Goodbye", "Adiós", "Au revoir", "Hoşça kalın", "再见", "さようなら", "안녕히 가세요"},
        // مطار وسفر
        {"وين بوابة المغادرة؟", "Where is the departure gate?", "¿Dónde está la puerta de embarque?", "Où est la porte d'embarquement ?", "Kalkış kapısı nerede?", "登机口在哪里？", "搭乗口はどこですか？", "탑승구는 어디인가요?"},
        {"هذا جواز سفري", "This is my passport", "Este es mi pasaporte", "Voici mon passeport", "Bu benim pasaportum", "这是我的护照", "これが私のパスポートです", "이게 제 여권입니다"},
        {"أنا مسافر للسياحة", "I'm travelling for tourism", "Viajo por turismo", "Je voyage pour le tourisme", "Turizm için seyahat ediyorum", "我是来旅游的", "観光で来ました", "관광하러 왔습니다"},
        {"وين استلام الحقائب؟", "Where is baggage claim?", "¿Dónde está la recogida de equipaje?", "Où est la récupération des bagages ?", "Bagaj teslim nerede?", "行李提取处在哪里？", "手荷物受取所はどこですか？", "수하물 찾는 곳은 어디인가요?"},
        {"ضاعت حقيبتي", "I lost my bag", "Perdí mi maleta", "J'ai perdu ma valise", "Valizimi kaybettim", "我的行李丢了", "荷物をなくしました", "가방을 잃어버렸어요"},
        {"شوكت تقلع الطيارة؟", "When does the flight depart?", "¿Cuándo sale el vuelo?", "Quand décolle l'avion ?", "Uçak ne zaman kalkıyor?", "飞机什么时候起飞？", "飛行機は何時に出発しますか？", "비행기는 언제 출발하나요?"},
        // فندق
        {"عندي حجز باسم…", "I have a reservation under the name…", "Tengo una reserva a nombre de…", "J'ai une réservation au nom de…", "… adına rezervasyonum var", "我预订了房间，名字是…", "…の名前で予約しています", "… 이름으로 예약했어요"},
        {"أريد غرفة لشخصين", "I want a room for two people", "Quiero una habitación para dos personas", "Je veux une chambre pour deux personnes", "İki kişilik bir oda istiyorum", "我想要一间双人房", "2人部屋をお願いします", "2인실로 부탁드립니다"},
        {"شكد سعر الليلة؟", "How much is it per night?", "¿Cuánto cuesta por noche?", "Combien coûte la nuit ?", "Geceliği ne kadar?", "每晚多少钱？", "1泊いくらですか？", "1박에 얼마인가요?"},
        {"الفطور مشمول؟", "Is breakfast included?", "¿El desayuno está incluido?", "Le petit-déjeuner est-il inclus ?", "Kahvaltı dahil mi?", "包含早餐吗？", "朝食は含まれていますか？", "조식이 포함되어 있나요?"},
        {"شنو كلمة سر الواي فاي؟", "What is the Wi-Fi password?", "¿Cuál es la contraseña del wifi?", "Quel est le mot de passe du wifi ?", "Wi-Fi şifresi nedir?", "Wi-Fi密码是什么？", "Wi-Fiのパスワードは何ですか？", "와이파이 비밀번호가 뭐예요?"},
        {"أريد أمدد إقامتي يوم", "I want to extend my stay by one day", "Quiero extender mi estancia un día", "Je veux prolonger mon séjour d'un jour", "Konaklamamı bir gün uzatmak istiyorum", "我想多住一天", "もう1日延泊したいです", "하루 더 묵고 싶어요"},
        // تكسي واتجاهات
        {"وديني لهذا العنوان", "Take me to this address", "Lléveme a esta dirección", "Emmenez-moi à cette adresse", "Beni bu adrese götürün", "请带我去这个地址", "この住所までお願いします", "이 주소로 가 주세요"},
        {"شكد الأجرة؟", "How much is the fare?", "¿Cuánto es la tarifa?", "Combien coûte la course ?", "Ücret ne kadar?", "车费多少钱？", "料金はいくらですか？", "요금이 얼마인가요?"},
        {"شغّل العداد لو سمحت", "Please turn on the meter", "Encienda el taxímetro, por favor", "Mettez le compteur, s'il vous plaît", "Taksimetreyi açar mısınız?", "请打表", "メーターをつけてください", "미터기를 켜 주세요"},
        {"وقف هنا لو سمحت", "Stop here, please", "Pare aquí, por favor", "Arrêtez-vous ici, s'il vous plaît", "Burada durun lütfen", "请在这里停", "ここで止めてください", "여기서 세워 주세요"},
        {"وين أقرب محطة مترو؟", "Where is the nearest metro station?", "¿Dónde está la estación de metro más cercana?", "Où est la station de métro la plus proche ?", "En yakın metro istasyonu nerede?", "最近的地铁站在哪里？", "一番近い地下鉄の駅はどこですか？", "가장 가까운 지하철역은 어디인가요?"},
        {"هذا المكان قريب لو بعيد؟", "Is this place near or far?", "¿Este lugar está cerca o lejos?", "Cet endroit est-il près ou loin ?", "Bu yer yakın mı uzak mı?", "这个地方近还是远？", "この場所は近いですか、遠いですか？", "여기는 가까운가요, 먼가요?"},
        // مطعم
        {"أريد طاولة لشخصين", "A table for two, please", "Una mesa para dos, por favor", "Une table pour deux, s'il vous plaît", "İki kişilik masa lütfen", "请给我们一张两人桌", "2人用の席をお願いします", "2인용 테이블 부탁드립니다"},
        {"شنو تنصحني آكل؟", "What do you recommend?", "¿Qué me recomienda?", "Que me recommandez-vous ?", "Ne tavsiye edersiniz?", "你推荐什么？", "おすすめは何ですか？", "무엇을 추천하시나요?"},
        {"بدون لحم خنزير لو سمحت", "No pork, please", "Sin cerdo, por favor", "Sans porc, s'il vous plaît", "Domuz eti olmasın lütfen", "不要猪肉，谢谢", "豚肉なしでお願いします", "돼지고기는 빼 주세요"},
        {"أريد مي", "I want water", "Quiero agua", "Je veux de l'eau", "Su istiyorum", "我想要水", "水をお願いします", "물 주세요"},
        {"الحساب لو سمحت", "The bill, please", "La cuenta, por favor", "L'addition, s'il vous plaît", "Hesap lütfen", "请结账", "お会計をお願いします", "계산서 주세요"},
        {"الأكل كلش طيب", "The food is very delicious", "La comida está muy rica", "La nourriture est délicieuse", "Yemek çok lezzetli", "食物非常好吃", "料理がとても美味しいです", "음식이 정말 맛있어요"},
        // تسوق وأسعار
        {"شكد سعر هذا؟", "How much does this cost?", "¿Cuánto cuesta esto?", "Combien coûte ceci ?", "Bu ne kadar?", "这个多少钱？", "これはいくらですか？", "이거 얼마인가요?"},
        {"هذا غالي هواية", "This is too expensive", "Esto es demasiado caro", "C'est trop cher", "Bu çok pahalı", "太贵了", "高すぎます", "너무 비싸요"},
        {"تكدر تنزّل السعر؟", "Can you lower the price?", "¿Puede bajar el precio?", "Pouvez-vous baisser le prix ?", "Fiyatı düşürebilir misiniz?", "可以便宜一点吗？", "値引きできますか？", "할인해 주실 수 있나요?"},
        {"أريد أشتري هذا", "I want to buy this", "Quiero comprar esto", "Je veux acheter ceci", "Bunu satın almak istiyorum", "我想买这个", "これを買いたいです", "이걸 사고 싶어요"},
        {"تقبلون بطاقة؟", "Do you accept card?", "¿Aceptan tarjeta?", "Acceptez-vous la carte ?", "Kart kabul ediyor musunuz?", "可以刷卡吗？", "カードは使えますか？", "카드 결제 되나요?"},
        // طوارئ ومساعدة
        {"ساعدني لو سمحت", "Please help me", "Ayúdeme, por favor", "Aidez-moi, s'il vous plaît", "Bana yardım edin lütfen", "请帮帮我", "助けてください", "도와주세요"},
        {"أحتاج طبيب", "I need a doctor", "Necesito un médico", "J'ai besoin d'un médecin", "Doktora ihtiyacım var", "我需要医生", "医者が必要です", "의사가 필요해요"},
        {"وين أقرب مستشفى؟", "Where is the nearest hospital?", "¿Dónde está el hospital más cercano?", "Où est l'hôpital le plus proche ?", "En yakın hastane nerede?", "最近的医院在哪里？", "一番近い病院はどこですか？", "가장 가까운 병원은 어디인가요?"},
        {"اتصل بالشرطة", "Call the police", "Llame a la policía", "Appelez la police", "Polisi arayın", "请报警", "警察を呼んでください", "경찰을 불러 주세요"},
        {"أنا تايه", "I'm lost", "Estoy perdido", "Je suis perdu", "Kayboldum", "我迷路了", "道に迷いました", "길을 잃었어요"},
        {"ما أحجي هاي اللغة", "I don't speak this language", "No hablo este idioma", "Je ne parle pas cette langue", "Bu dili konuşmuyorum", "我不会说这种语言", "この言語は話せません", "이 언어를 말할 수 없어요"},
        // أرقام وكلمات
        {"إي / لا", "Yes / No", "Sí / No", "Oui / Non", "Evet / Hayır", "是 / 不是", "はい / いいえ", "네 / 아니요"},
        {"اليوم / باجر", "Today / Tomorrow", "Hoy / Mañana", "Aujourd'hui / Demain", "Bugün / Yarın", "今天 / 明天", "今日 / 明日", "오늘 / 내일"},
        {"واحد، اثنين، ثلاثة", "One, two, three", "Uno, dos, tres", "Un, deux, trois", "Bir, iki, üç", "一、二、三", "一、二、三", "하나, 둘, 셋"},
        {"يمين / يسار", "Right / Left", "Derecha / Izquierda", "Droite / Gauche", "Sağ / Sol", "右 / 左", "右 / 左", "오른쪽 / 왼쪽"},
        {"مفتوح / مغلق", "Open / Closed", "Abierto / Cerrado", "Ouvert / Fermé", "Açık / Kapalı", "开门 / 关门", "開いている / 閉まっている", "열려 있어요 / 닫혀 있어요"},
        {"وين الحمّام؟", "Where is the bathroom?", "¿Dónde está el baño?", "Où sont les toilettes ?", "Tuvalet nerede?", "洗手间在哪里？", "トイレはどこですか？", "화장실은 어디인가요?"},
    };

    private Phrases() {}
}
