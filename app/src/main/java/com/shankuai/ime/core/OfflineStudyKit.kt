package com.shankuai.ime.core

/**
 * Pure Kotlin offline mini-dictionary & writing companion ("离线小词典 & 写作锦囊").
 * Provides compact, curated English lookup (/fy), Chinese idioms (/cy),
 * classic poetry (/gs), and modern quotes (/mj) with zero network access.
 */
object OfflineStudyKit {

    data class DictEntry(val word: String, val pos: String, val meaning: String)
    data class IdiomEntry(val idiom: String, val pinyin: String, val meaning: String)
    data class QuoteEntry(val text: String, val author: String)

    val EN_DICT: List<DictEntry> = listOf(
        DictEntry("apple", "n.", "苹果；an apple a day 一天一苹果"),
        DictEntry("abandon", "v.", "放弃；抛弃"),
        DictEntry("balance", "n./v.", "平衡；余额"),
        DictEntry("brilliant", "adj.", "极好的；聪颖的"),
        DictEntry("calm", "adj./v.", "平静的；使镇静"),
        DictEntry("cherish", "v.", "珍惜；珍爱"),
        DictEntry("clarity", "n.", "清晰；条理分明"),
        DictEntry("comfort", "n./v.", "安慰；舒适"),
        DictEntry("consistent", "adj.", "始终如一的；一致的"),
        DictEntry("curious", "adj.", "好奇的"),
        DictEntry("deadline", "n.", "截止日期"),
        DictEntry("delight", "n./v.", "愉快；使高兴"),
        DictEntry("detail", "n.", "细节；详情"),
        DictEntry("effort", "n.", "努力；尝试"),
        DictEntry("empathy", "n.", "共情；同理心"),
        DictEntry("ephemeral", "adj.", "短暂的；转瞬即逝的"),
        DictEntry("essential", "adj.", "必要的；本质的"),
        DictEntry("focus", "v./n.", "专注；焦点"),
        DictEntry("gentle", "adj.", "温柔的；轻柔的"),
        DictEntry("grateful", "adj.", "感激的"),
        DictEntry("habit", "n.", "习惯"),
        DictEntry("harmony", "n.", "和谐；融洽"),
        DictEntry("healing", "adj.", "治愈的"),
        DictEntry("honest", "adj.", "诚实的"),
        DictEntry("humble", "adj.", "谦逊的"),
        DictEntry("inspire", "v.", "启发；鼓舞"),
        DictEntry("journey", "n.", "旅程；历程"),
        DictEntry("kindness", "n.", "善良；体贴"),
        DictEntry("luminous", "adj.", "发光的；明亮的"),
        DictEntry("mindful", "adj.", "留心的；正念的"),
        DictEntry("moment", "n.", "片刻；瞬间"),
        DictEntry("momentum", "n.", "势头；动力"),
        DictEntry("nostalgia", "n.", "怀旧；乡愁"),
        DictEntry("optimism", "n.", "乐观"),
        DictEntry("patience", "n.", "耐心"),
        DictEntry("peace", "n.", "平静；和平"),
        DictEntry("persist", "v.", "坚持；持续"),
        DictEntry("potential", "n./adj.", "潜力；潜在的"),
        DictEntry("progress", "n./v.", "进步；进展"),
        DictEntry("quiet", "adj.", "安静的"),
        DictEntry("recover", "v.", "恢复；找回"),
        DictEntry("reflect", "v.", "反思；映照"),
        DictEntry("resilient", "adj.", "有韧性的；能迅速恢复元气的"),
        DictEntry("review", "v./n.", "复习；回顾"),
        DictEntry("serendipity", "n.", "不期而遇的美好；机缘巧合"),
        DictEntry("simple", "adj.", "简单的；朴素的"),
        DictEntry("sincere", "adj.", "真诚的"),
        DictEntry("solitude", "n.", "独处；宁静"),
        DictEntry("spark", "n./v.", "火花；激发"),
        DictEntry("steady", "adj.", "稳健的；持续的"),
        DictEntry("strength", "n.", "力量；长处"),
        DictEntry("subtle", "adj.", "微妙的；细腻的"),
        DictEntry("tender", "adj.", "温柔的；细腻的"),
        DictEntry("thrive", "v.", "茁壮成长；繁荣"),
        DictEntry("vivid", "adj.", "生动的；鲜明的"),
        DictEntry("wander", "v.", "漫步；徘徊"),
        DictEntry("warmth", "n.", "温暖；热情"),
        DictEntry("whisper", "v./n.", "低语；轻声说"),
        DictEntry("wonder", "n./v.", "惊奇；想知道"),
        DictEntry("zeal", "n.", "热情；干劲")
    )

    val IDIOMS: List<IdiomEntry> = listOf(
        IdiomEntry("一举两得", "yī jǔ liǎng dé", "做一件事同时收到两方面的好处"),
        IdiomEntry("循序渐进", "xún xù jiàn jìn", "按一定的步骤逐渐深入或提高"),
        IdiomEntry("厚积薄发", "hòu jī bó fā", "充分积累之后慢慢释放，形容功底深厚"),
        IdiomEntry("水到渠成", "shuǐ dào qú chéng", "条件成熟了，事情自然就成功"),
        IdiomEntry("脚踏实地", "jiǎo tà shí dì", "做事踏实认真，不浮躁"),
        IdiomEntry("任重道远", "rèn zhòng dào yuǎn", "担子重、路途远，需要长期坚持"),
        IdiomEntry("行云流水", "xíng yún liú shuǐ", "形容文章、书写或动作自然流畅"),
        IdiomEntry("恰到好处", "qià dào hǎo chù", "说话做事正好到了最合适的程度"),
        IdiomEntry("豁然开朗", "huò rán kāi lǎng", "突然明白过来，或眼前景象开阔"),
        IdiomEntry("不期而遇", "bù qī ér yù", "没有约定而意外相逢"),
        IdiomEntry("润物无声", "rùn wù wú shēng", "在不知不觉中给人带来温暖和帮助"),
        IdiomEntry("念念不忘", "niàn niàn bù wàng", "时时记挂在心里，无法忘怀"),
        IdiomEntry("小有名气", "xiǎo yǒu míng qì", "已经有了一定的好名声"),
        IdiomEntry("举重若轻", "jǔ zhòng ruò qīng", "处理繁难事务显得轻松自如"),
        IdiomEntry("融会贯通", "róng huì guàn tōng", "把各方面的知识融合成自己的理解"),
        IdiomEntry("柳暗花明", "liǔ àn huā míng", "困境之中突然出现新的转机")
    )

    val POEMS: List<QuoteEntry> = listOf(
        QuoteEntry("行到水穷处，坐看云起时。", "王维"),
        QuoteEntry("山重水复疑无路，柳暗花明又一村。", "陆游"),
        QuoteEntry("长风破浪会有时，直挂云帆济沧海。", "李白"),
        QuoteEntry("醉后不知天在水，满船清梦压星河。", "唐温如"),
        QuoteEntry("人间有味是清欢。", "苏轼"),
        QuoteEntry("人生到处知何似，应似飞鸿踏雪泥。", "苏轼"),
        QuoteEntry("海内存知己，天涯若比邻。", "王勃"),
        QuoteEntry("此心安处是吾乡。", "苏轼"),
        QuoteEntry("落霞与孤鹜齐飞，秋水共长天一色。", "王勃"),
        QuoteEntry("愿君千万岁，无岁不逢春。", "张九龄")
    )

    val QUOTES: List<QuoteEntry> = listOf(
        QuoteEntry("慢一点也没关系，重要的是你一直在往前走。", "山快手记"),
        QuoteEntry("凡是过往，皆为序章。", "莎士比亚"),
        QuoteEntry("生活明朗，万物可爱，人间值得，未来可期。", "温柔句子"),
        QuoteEntry("保持热爱，奔赴下一场山海。", "日常摘抄"),
        QuoteEntry("把今天照顾好，明天自然会来。", "山快手记"),
        QuoteEntry("星光不问赶路人，时光不负有心人。", "日常摘抄"),
        QuoteEntry("不必事事完美，完成往往比完美更重要。", "写作锦囊"),
        QuoteEntry("你所经历的每一次积累，都会在未来悄悄发光。", "山快手记")
    )

    fun lookupEnglish(query: String, limit: Int = 8): List<DictEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return EN_DICT.take(limit)
        val exact = EN_DICT.filter { it.word == q }
        val prefix = EN_DICT.filter { it.word != q && it.word.startsWith(q) }
        val contains = EN_DICT.filter { it.word != q && !it.word.startsWith(q) && (it.word.contains(q) || it.meaning.contains(q)) }
        return (exact + prefix + contains).take(limit)
    }

    fun lookupIdioms(query: String, limit: Int = 6): List<IdiomEntry> {
        val q = query.trim()
        if (q.isEmpty()) return IDIOMS.take(limit)
        return IDIOMS.filter { it.idiom.contains(q) || it.meaning.contains(q) || it.pinyin.contains(q, ignoreCase = true) }
            .take(limit)
    }

    fun pickPoems(offset: Int = 0, count: Int = 4): List<QuoteEntry> =
        rotatePick(POEMS, offset, count)

    fun pickQuotes(offset: Int = 0, count: Int = 4): List<QuoteEntry> =
        rotatePick(QUOTES, offset, count)

    private fun <T> rotatePick(list: List<T>, offset: Int, count: Int): List<T> {
        if (list.isEmpty()) return emptyList()
        val n = count.coerceAtMost(list.size)
        val start = ((offset % list.size) + list.size) % list.size
        return List(n) { i -> list[(start + i) % list.size] }
    }

    fun evaluateSlashCommand(cmd: String, rawLen: Int): List<Candidate> {
        return when {
            cmd.startsWith("fy") -> {
                val q = cmd.removePrefix("fy").trim()
                lookupEnglish(q, limit = 6).mapIndexed { idx, e ->
                    Candidate("${e.word} · ${e.pos} ${e.meaning}", rawLen, 2000.0 - idx * 10.0)
                }
            }
            cmd.startsWith("cy") -> {
                val q = cmd.removePrefix("cy").trim()
                lookupIdioms(q, limit = 5).mapIndexed { idx, e ->
                    Candidate("${e.idiom}：${e.meaning}", rawLen, 2000.0 - idx * 10.0)
                }
            }
            cmd == "gs" -> {
                pickPoems(0, 4).mapIndexed { idx, q ->
                    Candidate("${q.text} ——${q.author}", rawLen, 2000.0 - idx * 10.0)
                }
            }
            cmd == "mj" -> {
                pickQuotes(0, 4).mapIndexed { idx, q ->
                    Candidate(q.text, rawLen, 2000.0 - idx * 10.0)
                }
            }
            else -> emptyList()
        }
    }
}
