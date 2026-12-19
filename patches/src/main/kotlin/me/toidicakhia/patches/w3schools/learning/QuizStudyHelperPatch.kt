// patches/src/main/kotlin/me/toidicakhia/patches/w3schools/learning/QuizStudyHelperPatch.kt
package me.toidicakhia.patches.w3schools.learning

import app.morphe.patcher.patch.rawResourcePatch
import me.toidicakhia.patches.w3schools.misc.pairip.pairipLicenseBypassPatch
import me.toidicakhia.patches.w3schools.shared.*
import me.toidicakhia.patches.w3schools.shared.Constants.CATEGORY_LEARNING
import me.toidicakhia.patches.w3schools.shared.Constants.COMPATIBILITY_W3SCHOOLS
import me.toidicakhia.patches.w3schools.shared.Constants.IDENT

private val QUIZ_FOOTER_PRE_SUBMIT_REGEX = Regex(
    """(function $IDENT\(\{state:($IDENT)="disabled",label:$IDENT,onClick:$IDENT,onLearnWhy:($IDENT),showLearnWhy:($IDENT)=!0,onShowAnswer:($IDENT),onSkipTask:$IDENT,canSkipTask:$IDENT=!1,isSubmitting:$IDENT=!1,isAnswerRevealed:$IDENT=!1,onToggleCode:$IDENT,isCodeShown:$IDENT=!1\}\)\{[\s\S]{0,650}?\(0,($IDENT)\.jsxs\)\("div",\{[\s\S]{0,650}?children:\[[\s\S]{0,650}?)(\("correct"===\2\|\|"wrong"===\2\)&&)""",
)

private val QUIZ_RESET_SETTERS_REGEX = Regex(
    """(($IDENT)=\(($IDENT),($IDENT),($IDENT)=\[\]\)=>\{($IDENT)\(\3\?\4:null\),($IDENT)\(\3\?\5:\[\]\),($IDENT)\(\[\]\),($IDENT)\(\[\]\),$IDENT\(null\),$IDENT\(\3\)\})""",
)

private val QUIZ_ON_SHOW_ANSWER_REGEX = Regex(
    """(onClick:\(\)=>\{(?:"next"===$IDENT\?$IDENT\?\.label\?$IDENT\.next\(\):$IDENT\(\):)($IDENT)\?$IDENT\?$IDENT\(\):($IDENT)\(\):[\s\S]{0,140}?\},onLearnWhy:\(\)=>$IDENT\(!0\),showLearnWhy:!!$IDENT,onShowAnswer:)("fill-in-blank"===($IDENT)\.type&&0===\5\.options\.length\?\(\)=>\{if\("fill-in-blank"!==\5\.type\)return;if\(($IDENT)\)\{($IDENT)\(($IDENT)\.current\),($IDENT)\(!1\);return\}let $IDENT=($IDENT)\(\5\);\8\.current=($IDENT),\7\($IDENT\),\9\(!0\)\}:void 0)""",
)

internal val QUIZ_STUDY_HELPER_TOGGLE = AkiraToggleSpec(
    key = AkiraRuntime.KEY_QUIZ_STUDY_HELPER,
    title = "Quiz study helper",
    description = "Show Fill answer and Learn why buttons across all quiz question types",
    category = CATEGORY_LEARNING,
    defaultEnabled = true,
)

internal fun quizStudyHelperBootstrapSnippet(): String {
    val duelKey = AkiraRuntime.jsEscape(AkiraRuntime.DUEL_CACHE_STORAGE_KEY)
    return "(()=>{" +
        "let R=globalThis.${AkiraRuntime.HELPER_GLOBAL};if(!R)return;" +
        "let dk=\"$duelKey\",dc=null," +
        "H=(o,p)=>Object.prototype.hasOwnProperty.call(o,p)," +
        "B=k=>\"__proto__\"===k||\"constructor\"===k||\"prototype\"===k," +
        "D=o=>{let r=Object.create(null);if(o&&\"object\"==typeof o&&!Array.isArray(o)){let ks=Object.keys(o),s=ks.length>2000?ks.length-2000:0;for(let i=s;i<ks.length;i++){let p=ks[i],v=o[p];!B(p)&&Number.isInteger(v)&&v>=0&&(r[p]=v)}}return r}," +
        "L=()=>{if(dc)return dc;try{return dc=D(JSON.parse(localStorage.getItem(dk)||\"{}\"))}catch{return dc=Object.create(null)}}," +
        "W=m=>{let ks=Object.keys(m);if(ks.length>2000)for(let i=0;i<ks.length-2000;i++)delete m[ks[i]];try{localStorage.setItem(dk,JSON.stringify(m))}catch{}}," +
        "N=s=>\"string\"==typeof s?s.replace(/\\r\\n/g,\"\\n\").trim():\"\"," +
        "F=s=>{let h=2166136261;for(let i=0;i<s.length;i++)h=Math.imul(h^s.charCodeAt(i),16777619);return(h>>>0).toString(16)}," +
        "M=q=>\"locate-error-line\"===q.type?(\"string\"==typeof q.code&&q.code.length>0?q.code.split(\"\\n\").length:0):(Array.isArray(q.options)?q.options.length:0)," +
        "K=q=>{let id=\"string\"==typeof q.qId?q.qId.trim():\"\",pk=id&&!B(id)?\"q:\"+id:\"\",pr=N(q.prompt),cd=N(q.code),op=Array.isArray(q.options)?q.options.map(o=>\"string\"==typeof o?N(o):(o&&\"object\"==typeof o&&\"string\"==typeof o.text?N(o.text):\"\")).join(\"\\0\"):\"\",hk=pr||cd?\"h:\"+F(N(q.type)+\"\\0\"+pr+\"\\0\"+cd+\"\\0\"+op):\"\";return[pk,hk]};" +
        "try{globalThis.addEventListener?.(\"storage\",e=>{(!e||null===e.key||e.key===dk)&&(dc=null)})}catch{}" +
        "R.actAns=t=>{" +
        "if(!t||\"object\"!=typeof t)return null;" +
        "let ty=t.taskType;" +
        "if(\"multiple_choice\"===ty||\"guess_the_output\"===ty||\"spot_the_error\"===ty){" +
        "let ci=t.correctOptionIndexes;if(!Array.isArray(ci)||0===ci.length)return null;" +
        "let len=Array.isArray(t.options)?t.options.length:1/0;if(0===len)return null;" +
        "if(\"multiple_choice\"===ty&&t.allowMultiple)return ci.every(i=>Number.isInteger(i)&&i>=0&&i<len)?[...ci]:null;" +
        "let i=ci[0];return Number.isInteger(i)&&i>=0&&i<len?i:null}" +
        "if(\"locate_error_line\"===ty){" +
        "let ln=t.lineNumberWithError;if(!Number.isInteger(ln)||ln<1)return null;" +
        "let cd=t.codeWithError??t.codeSnippet;" +
        "if(\"string\"==typeof cd&&cd.length>0&&ln>cd.split(\"\\n\").length)return null;" +
        "return{lineNumber:ln}}" +
        "if(\"fill_in_the_blank\"===ty){" +
        "let bs=t.blanks;if(!Array.isArray(bs)||0===bs.length)return null;" +
        "let os=t.options,out=[];" +
        "for(let idx=0;idx<bs.length;idx++){" +
        "let bl=bs[idx];if(!bl||\"object\"!=typeof bl)return null;" +
        "let v=(Array.isArray(bl.acceptedAnswers)?bl.acceptedAnswers.find(x=>\"string\"==typeof x&&x.trim()):void 0)" +
        "??(\"string\"==typeof bl.correctAnswer&&bl.correctAnswer.trim()?bl.correctAnswer:void 0)" +
        "??(Number.isInteger(bl.correctOptionIndex)&&bl.correctOptionIndex>=0?os?.[bl.correctOptionIndex]:void 0)" +
        "??(Array.isArray(os)&&os.length===bs.length?os[idx]:void 0);" +
        "if(\"string\"!=typeof v||!v.trim())return null;out.push(v)}" +
        "return out}" +
        "if(\"refactor_code\"===ty){" +
        "let i=t.correctRefactoredCodeOptionIndex;if(!Number.isInteger(i)||i<0)return null;" +
        "if(Array.isArray(t.suggestedRefactoredCodeOptions)&&i>=t.suggestedRefactoredCodeOptions.length)return null;" +
        "return{optionIndex:i}}" +
        "if(\"coding_challenge\"===ty||\"free_text\"===ty){" +
        "let s=t.suggestedSolution;return\"string\"==typeof s&&s.trim()?s:null}" +
        "return null};" +
        "R.duel={" +
        "get:q=>{" +
        "if(!q||\"object\"!=typeof q)return null;" +
        "let mx=M(q);if(mx<=0)return null;" +
        "let[pk,hk]=K(q);if(!pk&&!hk)return null;" +
        "let m=L();" +
        "if(pk&&H(m,pk)){let v=m[pk];if(Number.isInteger(v)&&v>=0&&v<mx)return v}" +
        "if(hk&&H(m,hk)){let v=m[hk];if(Number.isInteger(v)&&v>=0&&v<mx)return v}" +
        "return null}," +
        "set:(q,idx)=>{" +
        "if(!q||\"object\"!=typeof q||!Number.isInteger(idx)||idx<0)return!1;" +
        "let mx=M(q);if(mx<=0||idx>=mx)return!1;" +
        "let[pk,hk]=K(q);if(!pk&&!hk)return!1;" +
        "let m=L();" +
        "if(pk){delete m[pk];m[pk]=idx}" +
        "if(hk){delete m[hk];m[hk]=idx}" +
        "W(m);return!0}," +
        "clear:()=>{dc=Object.create(null);try{localStorage.removeItem?localStorage.removeItem(dk):localStorage.setItem(dk,\"{}\")}catch{}}" +
        "}" +
        "})()"
}

internal fun quizStudyHelperRules(): List<ChunkRule> {
    val enabledCheck = AkiraRuntime.enabledExpr(
        QUIZ_STUDY_HELPER_TOGGLE.key,
        QUIZ_STUDY_HELPER_TOGGLE.defaultEnabled,
    )
    return listOf(
        ChunkRule(
            id = "QuizStudyHelper.footerPreSubmitActions",
            prefilter = { it.contains("isAnswerRevealed:") && it.contains("Wrong Answer") },
            regex = QUIZ_FOOTER_PRE_SUBMIT_REGEX,
            transform = { match ->
                val prefix = match.groupValues[1]
                val stateArg = match.groupValues[2]
                val learnWhyArg = match.groupValues[3]
                val showLearnWhyArg = match.groupValues[4]
                val showAnswerArg = match.groupValues[5]
                val jsxMod = match.groupValues[6]
                val postSubmitBlock = match.groupValues[7]

                val preSubmitBar =
                    "$enabledCheck&&(\"disabled\"===$stateArg||\"enabled\"===$stateArg)&&($showAnswerArg||$showLearnWhyArg&&$learnWhyArg)&&" +
                            "(0,$jsxMod.jsxs)(\"div\",{className:\"flex w-full items-center justify-end gap-1\"," +
                            "children:[" +
                            "$showAnswerArg&&(0,$jsxMod.jsx)(\"button\",{type:\"button\",onClick:$showAnswerArg,className:\"akira-target akira-focus rounded-sm bg-transparent px-3 py-1\"," +
                            "children:(0,$jsxMod.jsx)(\"span\",{className:\"font-mono text-sm font-normal leading-5 text-[color:var(--base-text-muted)]\",children:\"Fill answer\"})})," +
                            "$showLearnWhyArg&&$learnWhyArg&&(0,$jsxMod.jsx)(\"button\",{type:\"button\",onClick:$learnWhyArg,className:\"akira-target akira-focus rounded-sm bg-transparent px-3 py-1\"," +
                            "children:(0,$jsxMod.jsx)(\"span\",{className:\"font-mono text-sm font-normal leading-5 text-[color:var(--base-text-muted)]\",children:\"Learn why\"})})" +
                            "]}),"
                "$prefix$preSubmitBar$postSubmitBlock"
            },
        ),
        ChunkRule(
            id = "QuizStudyHelper.registerFillHelper",
            prefilter = { it.contains("isAnswerRevealed:") && it.contains("onShowAnswer:") },
            regex = QUIZ_RESET_SETTERS_REGEX,
            transform = { match ->
                val orig = match.groupValues[1]
                val setSingle = match.groupValues[6]
                val setMulti = match.groupValues[7]
                val setOrder = match.groupValues[8]
                val setBlanks = match.groupValues[9]

                "$orig,__akiraFill=(__q,__iI)=>{" +
                        "if(\"fill-in-blank\"===__q.type)return $setBlanks(__iI(__q)),!0;" +
                        "if(\"multiple-choice\"===__q.type)return __q.correctAnswers?$setMulti([...__q.correctAnswers]):$setSingle(__q.correctAnswer),!0;" +
                        "if(\"locate-error-line\"===__q.type)return $setSingle(__q.correctAnswer),!0;" +
                        "if(\"spot-the-error\"===__q.type)return $setSingle(__q.correctTokenIndex),!0;" +
                        "if(\"put-in-order\"===__q.type)return $setOrder([...__q.correctOrder]),!0;" +
                        "return!1}"
            },
        ),
        ChunkRule(
            id = "QuizStudyHelper.allTypesShowAnswer",
            prefilter = { it.contains("isAnswerRevealed:") && it.contains("onShowAnswer:") },
            regex = QUIZ_ON_SHOW_ANSWER_REGEX,
            transform = { match ->
                val prefix = match.groupValues[1]
                val hasCheckedVar = match.groupValues[2]
                val resetWrongFn = match.groupValues[3]
                val stockExpr = match.groupValues[4]
                val qVar = match.groupValues[5]
                val revealedVar = match.groupValues[6]
                val setBlanksFn = match.groupValues[7]
                val draftRef = match.groupValues[8]
                val setRevealedFn = match.groupValues[9]
                val fillBlanksFn = match.groupValues[10]
                val blanksVar = match.groupValues[11]

                // Pre-submit (!hasChecked) fills state without setting isAnswerRevealed so Check evaluates normally.
                val helperHandler =
                    "\"lesson\"!==$qVar.type?()=>{" +
                            "if(!$hasCheckedVar){__akiraFill($qVar,$fillBlanksFn);return}" +
                            "if(\"fill-in-blank\"===$qVar.type){if($revealedVar){$setBlanksFn($draftRef.current),$setRevealedFn(!1);return}$draftRef.current=$blanksVar,$setBlanksFn($fillBlanksFn($qVar)),$setRevealedFn(!0);return}" +
                            "if($revealedVar){$resetWrongFn(),$setRevealedFn(!1);return}" +
                            "__akiraFill($qVar,$fillBlanksFn),$setRevealedFn(!0)" +
                            "}:void 0"
                "$prefix($enabledCheck?$helperHandler:($stockExpr))"
            },
        ),
    )
}

@Suppress("unused")
val quizStudyHelperPatch = rawResourcePatch(
    name = "Quiz study helper",
    description = "Adds Fill answer and Learn why controls before submitting and unlocks Show answer across all quiz question types when you get stuck. Can be toggled on/off in Settings -> W3Schools patches.",
    default = false,
) {
    compatibleWith(COMPATIBILITY_W3SCHOOLS)
    category(CATEGORY_LEARNING)

    dependsOn(pairipLicenseBypassPatch, jsChunkWorkspacePatch)

    execute {
        CssWorkspace.ensureAkiraUiStyles(this)
        JsChunkWorkspace.registerPreservedStorageKey(AkiraRuntime.DUEL_CACHE_STORAGE_KEY)
        JsChunkWorkspace.registerBootstrapSnippet("quiz-study-helper", quizStudyHelperBootstrapSnippet())
        JsChunkWorkspace.registerToggle(QUIZ_STUDY_HELPER_TOGGLE)
        JsChunkWorkspace.registerRules("Quiz study helper", quizStudyHelperRules())
    }
}
