"""Deterministic primary-school lessons. Diagrams are revealed only after answering."""
from collections import Counter
from pathlib import Path
import json
import random


def add_lessons(rows):
    def lesson(code, grade, domain, topic, question, answer, others, explanation, diagram=""):
        uid = f"PX{grade}-{code}"
        options = [str(answer), *map(str, others)]
        random.Random(uid).shuffle(options)
        assert len(set(options)) == len(options) == 4, (uid, options)
        rows.append(dict(id=uid, grade=grade, domain=domain, topic=topic,
                         kind="单选题", stars=grade, question=question, answer=str(answer),
                         options=options, explanation=explanation, diagram=diagram,
                         source="万象探险家原创练习", source_explanation=explanation,
                         explanation_method="primary_lesson"))
        if "-" in code and code.rsplit("-",1)[1].isdigit():
            rows[-1]["family"] = code.rsplit("-",1)[0]

    def nearby(n, unit="", step=1):
        return [f"{v}{unit}" for v in (n-step, n+step, n+2*step)]

    math, life = "逻辑与数学", "生活常识"
    lines = []
    for filename in ("primary_lessons.psv","extra_lessons.psv"):
        lines.extend(Path(__file__).with_name(filename).read_text("utf8").splitlines())
    for raw in lines:
        if not raw or raw.startswith("#"):
            continue
        key,g,domain,topic,q,a,b,c,d,note = raw.split("|")
        lesson(key,int(g),domain,topic,q,a,[b,c,d],note)

    for g in range(1,7):
        # Each challenge has an independent ID. Related examples stay together
        # for practice but random exploration rotates among question families.
        for i, (place, item, unit) in enumerate([
                ("图书角","绘本","本"),("水果店","苹果","个"),("运动场","跳绳","根"),
                ("美术室","画笔","支"),("小花园","向日葵","盆"),("文具店","橡皮","块"),
                ("茶楼","虾饺","只"),("手工课","彩纸","张"),("花市","年花","盆"),
                ("农场","鸡蛋","个"),("球场","篮球","个"),("面包店","蛋挞","个"),
                ("邮局","邮票","张"),("小卖部","牛奶","盒"),("书店","字典","本"),
                ("展览馆","相片","张"),("活动室","拼图","盒"),("教室","椅子","把"),
                ("游乐园","气球","个"),("饼屋","月饼","个")]):
            code = f"supply-{i:02}"
            a,b = 5+i%6, 2+(i*3+i//6)%5
            if g==1:
                n = a+b
                q = f"{place}有{a}{unit}{item}，又添了{b}{unit}。现在有几{unit}{item}？"
                note = f"先数原来的{a}{unit}，再接着数{b}个数。合在一起是{a}＋{b}＝{n}（{unit}）。"
                picture = f"dots:{a}:{b}"
            elif g==2:
                n = a*5-b
                q = f"{place}原有{a*5}{unit}{item}，拿走{b}{unit}。还剩多少{unit}？"
                note = f"拿走后数量减少，用减法。{a*5}－{b}＝{n}，再加回{b}就能验算。"
                picture = f"bar:{n}:{b}"
            elif g==3:
                n = a*b
                q = f"{place}把{item}分成{b}组，每组{a}{unit}。一共有多少{unit}？"
                note = f"每组同样多，可以把{b}个{a}相加，也可以用{a}×{b}＝{n}（{unit}）。"
                picture = f"grid:{a}:{b}"
            elif g==4:
                n=a+b
                q=f"{place}把{n*b}{unit}{item}平均分给{b}个小组。每组能分到多少{unit}？"
                note=f"平均分就是每组一样多。{n*b}÷{b}＝{n}，用{n}×{b}＝{n*b}检验。"
                picture=f"grid:{n}:{b}"
            elif g==5:
                n = a*3
                q=f"{place}连续三天分别收到{n-b}、{n+b}、{n}{unit}{item}。平均每天收到多少{unit}？"
                note=f"第二天比{n}多{b}，正好补给第一天。三天移多补少后，每天都是{n}{unit}。"
                picture=f"chart:{n-b}:{n+b}:{n}"
            else:
                n=a*b
                q=f"{place}有{n*4}{unit}{item}，其中25%已经取走。取走的有多少{unit}？"
                note=f"25%表示每100份中的25份，正好是四分之一。把{n*4}{unit}{item}平均分成4份，取走一份就是{n}{unit}。"
                picture="fraction:1:4"
            lesson(code,g,math,"生活中的计算",q,n,nearby(n),note,picture)

        for i in range(20):
            step = 1+i%3 if g==1 else 2+i%7 if g==2 else 3+i%10
            start = 1+i//3 if g==1 else 6+i//7+g*2
            if g==1 and start+4*step>20:
                start-=1
            seq=[start+j*step for j in range(5)]
            if g in (2,4,6):
                seq.reverse()
            hole={1:4,2:4,3:2,4:1,5:3,6:2}[g]
            n=seq[hole]
            line="、".join("□" if j==hole else str(x) for j,x in enumerate(seq))
            sign = "加" if seq[0]<seq[-1] else "减"
            # Show the rule with two adjacent clues that the child can see.
            left,right = seq[-2:] if hole < 2 else seq[:2]
            lesson(f"step-{i}",g,math,"数列与规律",f"每次{sign}相同的数，{line}。方框里填几？",
                   n,nearby(n),f"从{left}到{right}，每次{sign}{step}。从{seq[hole-1]}再{sign}{step}，正好得到{n}。",
                   "steps:"+":".join(map(str,seq)))

    def clock(minutes):
        return f"{minutes//60:02}:{minutes%60:02}"

    for g in range(2,7):
        for i in range(24):
            activity = ["阅读","合唱","绘画","运动","围棋","书法"][i%6]
            start = (8+i%4+(4 if g>=4 else 0))*60+(i//4)*5
            duration = (10+i%5*5 if g==2 else 40+i%8*5 if g==3 else 50+(i*7)%50)
            end = start+duration
            if g in (2,3):
                question=f"{activity}从{clock(start)}开始，持续{duration}分钟。几点结束？"
                ans=clock(end)
                wrong=[clock(end+x) for x in (-5,5,10)]
                note=f"从{clock(start)}起，分针向前走{duration//5}大格，每大格5分钟，到{clock(end)}。"
            elif g==4:
                question=f"{activity}从{clock(start)}到{clock(end)}，一共多少分钟？"
                ans=duration
                wrong=nearby(ans,step=10)
                note=f"先走到下一个整点，经过{60-start%60}分钟，再走{end%60}分钟，共{duration}分钟。"
                if start//60==end//60:
                    note=f"两个时刻在同一小时内，只要看分钟数。{end%60}－{start%60}＝{duration}，一共{duration}分钟。"
                elif end//60-start//60>1:
                    note=f"把两个时刻都换成从零点起的分钟数。结束时是{end}分，开始时是{start}分，相差{duration}分。"
            elif g==5:
                question=f"{activity}要练{duration}分钟，打算{clock(end)}结束。应该几点开始？"
                ans=clock(start)
                wrong=[clock(start+x) for x in (-10,10,15)]
                note=f"从结束时间往回推。{clock(end)}往前{duration}分钟是{clock(start)}，加回这段时间可检验。"
            else:
                rest=5*(i%3+1)
                ans=duration-rest
                question=f"{activity}活动从{clock(start)}到{clock(end)}，中途休息{rest}分钟，实际练了多少分钟？"
                wrong=[duration,ans-5,duration+rest]
                note=f"从开始到结束共{duration}分钟，休息时间不算练习。{duration}－{rest}＝{ans}（分钟）。"
            lesson(f"clock-{i}",g,life,"读懂时间表",question,ans,wrong,note,f"clock:{start}:{end}")

    # Apply the same reasoning in different contexts. These are practice
    # variants, not independent facts: the app spaces siblings apart.
    days = ["星期"+x for x in "一二三四五六日"]
    things = "铅笔 练习本 橡皮 水彩笔 书签 卡纸 文件夹 画纸 胶带 纸盒 毛笔 贴纸 笔袋 笔记本 直尺 彩带 小本子 明信片 画册 便签".split()
    places = "公园 车站 花店 体育馆 剧院 邮局 超市 书店 图书馆 博物馆 音乐厅 茶楼 游泳馆 少年宫 学校 科技馆 商场 球场 电影院 画室".split()
    colours = ["红","黄","蓝","绿"]
    for g in range(1,7):
        for i in range(20):
            thing = things[i]
            place = places[i]
            # Calendar: advance/rewind days, whole weeks, recurring lessons.
            offset = (i//7+1) + [0,0,6,13,20,27,34][g]
            today = i%7
            forward = g in (1,3,5)
            delta = offset if forward else -offset
            target = (today+delta)%7
            direction = "后" if forward else "前"
            clue = f"今天是{days[today]}，{offset}天{direction}是星期几？"
            path = [days[(today+(j if forward else -j))%7] for j in range(abs(delta)%7+1)]
            weeks,tail=divmod(offset,7)
            note = (f"每7天又回到同一个星期几。{offset}天里有{weeks}整周，还剩{tail}天。" if weeks else
                    "今天不算，明天才是第1天。")
            note += f"从{days[today]}往{'后' if forward else '前'}数{tail}天，是{days[target]}。"
            if not tail:
                note=f"{offset}天正好是{weeks}整周。相隔整周，星期不变，还是{days[today]}。"
                path=[days[today],f"相隔{weeks}周",days[today]]
            lesson(f"week-{i}",g,life,"看日历",clue,days[target],
                   [days[(target+k)%7] for k in (-1,1,2)],note,"path:"+":".join(path))

            # Four possible orientations. Reason with a compass rose rather than coordinates.
            directions="北东南西"
            facing=(i+g)%4
            turn_rng = random.Random(i*17+g)
            turns = [turn_rng.choice([1,-1,2]) for _ in range(g-1)]
            origin=f"从{place}出发，面朝{directions[facing]}方"
            path=[directions[facing]]
            for t in turns:
                facing=(facing+t)%4
                path.append(directions[facing])
            instruction="、".join({1:"向右转",-1:"向左转",2:"向后转"}[t] for t in turns)
            dest=path[-1]
            if g<3:
                # Young children practise left and right using an ordered row.
                row=[places[(i+j)%20] for j in range(4)]
                take_left=i%2==0
                index=1 if g==1 else 2
                if not take_left: index=3-index
                step=1 if g==1 else 2
                dest=row[index-step if take_left else index+step]
                q=f"从左到右排着{'、'.join(row)}。{row[index]}{'左' if take_left else '右'}边第{step}个是什么地方？"
                note=f"先找到{row[index]}，不要数它自己，向{'左' if take_left else '右'}移动{step}格，就到了{dest}。"
                lesson(f"place-{i}",g,life,"左右与位置",q,dest,[x for x in row if x!=dest],note,"path:"+":".join(row))
            else:
                lesson(f"course-{i}",g,"地理","地图与方向",f"{origin}，依次{instruction}。最后面朝哪一方？",
                    dest,[x for x in directions if x!=dest],
                    f"{place}出发时面朝{path[0]}。右转是顺时针转90度，左转方向相反，向后转半圈。方向依次是{'、'.join(path)}。","path:"+":".join(path))

            # Price tags use whole yuan, except the older grades' tenths.
            a,b=2+i%5, 2+i//5
            if g==1:
                ans=10-a
                q=f"一份{thing}{a}元，付10元。应找回几元？"
                note=f"从{a}数到10，还要加{ans}。付的10元分成买{thing}的{a}元和找回的{ans}元。"
                fig=f"bar:{ans}:{a}"
            elif g==2:
                ans=a+b
                q=f"一份{thing}{a}元，一个纸袋{b}元。各买一份共几元？"
                note=f"两张价格牌都要算，把{a}元和{b}元合起来，共{ans}元。"
                fig=f"dots:{a}:{b}"
            elif g==3:
                ans=50-a*b
                q=f"买{b}份{thing}，每份{a}元，付50元，应找回几元？"
                note=f"先求总价，{a}×{b}＝{a*b}元。用付的50元减去{a*b}元，还剩{ans}元。"
                fig=f"bar:{ans}:{a*b}"
            elif g==4:
                ans=2*b+1
                q=f"有{a*ans+1}元，{thing}每份{a}元，最多买几份？"
                note=f"{a*ans+1}÷{a}＝{ans}余1。余下的1元不够再买一份，所以只能买{ans}份。"
                fig=""
            elif g==5:
                ans=a*10+b
                q=f"一份{thing}标价{a}.{b}元，相当于多少角？"
                note=f"1元是10角。{a}元换成{a*10}角，小数点后的{b}表示{b}角，合起来是{ans}角。"
                fig=""
            else:
                ans=a*b
                q=f"一套{thing}原价{a*10}元，按原价的{b*10}%出售，现价几元？"
                note=f"把原价平均分成10份，每份{a}元。现价占{b}份，所以付{a}×{b}＝{ans}元。"
                fig=f"fraction:{b}:10"
            lesson(f"shop-{i}",g,life,"购物小管家",q,ans,nearby(ans),note,fig)

            # Reading data and body movement. All quantities stay concrete.
            events="跳绳 踢毽子 拍球 拍手".split()
            sport=events[i%4]
            first=2+i//4+g
            second=first+1+i%4
            third=second+1+i//5
            if g==1:
                ans=second-first
                q=f"小文{sport}，第一次{first}下，第二次{second}下。第二次多几下？"
                note=f"让两行前{first}个一一配对，第二行会多出{ans}个。这就是两次相差的数量。"
                fig=f"dots:{first}:{second}"
            elif g==2:
                ans=first+second+third
                q=f"小文连续三天{sport}，每天的次数分别是{first}、{second}、{third}。三天一共多少次？"
                note=f"先算前两天的{sport}次数，{first}＋{second}＝{first+second}。再加上第三天的{third}次，三天共{ans}次。"
                fig=f"chart:{first}:{second}:{third}"
            elif g==3:
                ans=third-first
                q=f"连续三天{sport}的记录是{first}、{second}、{third}次。最多与最少相差几次？"
                note=f"最长的横条表示{third}次，最短的表示{first}次。相差{third}－{first}＝{ans}次。"
                fig=f"chart:{first}:{second}:{third}"
            elif g==4:
                ans=third*3-first-second
                q=f"三天{sport}平均每天{third}次，前两天分别是{first}和{second}次，第三天多少次？"
                note=f"三天{sport}总数为{third}×3＝{third*3}次。依次减去第一天的{first}次和第二天的{second}次，还剩{ans}次。"
                fig=f"chart:{first}:{second}:{ans}"
            elif g==5:
                ans=second
                q=f"小文每天练习{sport}{first}分钟，累计练了{first*second}分钟，共练了几天？"
                note=f"把总时间分成每份{first}分钟，能分几份就是几天。{first*second}÷{first}＝{ans}。"
                fig=""
            else:
                second=8+i
                ans=second
                q=f"两人练{sport}的时间比为1∶2，共计{3*second}分钟，练得少的用了几分钟？"
                note=f"两人练{sport}的时间合起来有3份，其中1份是{3*second}÷3＝{second}分钟。"
                fig="fraction:1:3"
            lesson(f"sport-{i}",g,math,"运动记录",q,ans,nearby(ans),note,fig)

            rng=random.Random(f"pattern-{g}-{i}")
            shapes=rng.sample(colours,4)
            k=2 if g==1 else 3 if g<4 else 4
            block=shapes[:k]
            pos=5+i%3 if g<3 else 10+g*5+i
            correct=block[(pos-1)%k]
            q=f"{place}门前的小旗从第一面起，按{'、'.join(block)}循环。第{pos}面是什么颜色？"
            if g<3:
                chain=[block[j%k] for j in range(pos)]
                note=f"{place}门前的旗子每{k}面排成一组。按{'、'.join(block)}的顺序重复，第{pos}面是{correct}色。"
            else:
                chain=block
                sets,left=divmod(pos-1,k)
                note=f"{place}门前从{block[0]}旗开始，每{k}面一组。跳过{sets}整组的{sets*k}面，再从组头数到第{left+1}面，得到{correct}色。"
            lesson(f"repeat-{i}",g,math,"循环规律",q,correct,[c for c in colours if c!=correct],note,
                   "path:"+":".join(chain))

            # A route has one more stop than the number of sections.
            begin=2+i%4
            last=begin+3+i//4
            if g==1:
                ans=last-begin
                q=f"{place}在第{last}站，小安从第{begin}站上车。要再坐几站才能到？"
                note=f"上车的第{begin}站不算第一站，从第{begin+1}站数到第{last}站，共坐{ans}站。"
                fig="steps:"+":".join(map(str,range(begin,last+1)))
            elif g==2:
                ans=last-begin+1
                q=f"去{place}的车从第{begin}站到第{last}站，每站都停。两头都算，共停靠几站？"
                note=f"第{begin}站到第{last}站共有{last-begin}段。算上起点和每一段的终点，共停{ans}站。"
                fig="steps:"+":".join(map(str,range(begin,last+1)))
            elif g==3:
                ans=(last-begin)*b
                q=f"从第{begin}站到第{last}站的{place}，每相邻两站正好用{b}分钟，一共几分钟？"
                note=f"路程分成{last}－{begin}＝{last-begin}段，每段用{b}分钟，乘起来是{ans}分钟。"
                fig="steps:"+":".join(map(str,range(begin,last+1)))
            elif g==4:
                ans=(last-begin)*100*a
                q=f"从第{begin}站到第{last}站的{place}，每段路长{a*100}米，全程几米？"
                note=f"先数站与站之间有{last-begin}段，再用{last-begin}×{a*100}算出全程是{ans}米。"
                fig=""
            elif g==5:
                ans=b+1
                q=f"{place}门前笔直的小路长{a*b}米，从起点起每隔{a}米放一盆花，两端都放，要几盆？"
                note=f"小路分成{a*b}÷{a}＝{b}段。每段末尾一盆，再加起点一盆，共{ans}盆。"
                fig=""
            else:
                ans=a*b
                q=f"环绕{place}一周的步道长{a*b*5}米，每5米插一面旗，起点和终点重合，共插几面？"
                note=f"绕{place}一周共有{a*b*5}÷5＝{ans}段。最后一段的终点就是出发点，只需在每段的起点各插一面。"
                fig=""
            lesson(f"trip-{i}",g,math,"路程与间隔",q,ans,nearby(ans,step=100 if g==4 else 1),note,fig)

            if g < 3:
                continue
            # Read an instruction, identify the relevant part and reconstruct the order.
            names = rng.sample("小林 阿青 小航 可可 乐乐 安安 小鱼 小南 小桐 小文".split(),4)
            x,y,z,w=names
            prompts={
                3:(f"{x}比{y}先到{place}，{z}比{y}晚到，{w}是最后到的。谁先到达？",0),
                4:(f"在{place}集合，{y}排在{x}后面，{z}排在{y}后面，{w}排在{z}后面。四人中谁是第二个？",1),
                5:(f"四人去{place}，{w}最后到，{x}最先到，{z}比{y}晚到。谁是倒数第二个？",2),
                6:(f"在{place}门前排队，{z}紧跟在{y}后面，{x}在{y}前面，{w}既没有排在{x}前面，也没有排在{y}前面。四人中谁在最后？",3)
            }
            text,k=prompts[g]
            note=[f"{x}早于{y}，{y}又早于{z}。{w}最后到，所以最先到的是{x}。",
                  f"把每个“后面”连起来，{x}在前，接下来是{y}，再往后才是{z}和{w}。",
                  f"到{place}的第一人是{x}，最后一人是{w}。中间两人里{z}比{y}来得晚，所以紧挨着最后一人的是{z}。",
                  f"{x}在{y}前，{z}紧跟{y}。{w}不能在前两人前面，也不能插到紧跟的两人中间，只能排最后。"][g-3]
            lesson(f"order-{i}",g,math,"推理与排序",text,names[k],[v for v in names if v!=names[k]],note,"path:"+":".join(names))

            # Read a four-stop timetable or notice. These ask about a different
            # attribute by grade and include both text labels and numbers.
            route=[places[(i+j*3+g)%20] for j in range(4)]
            times=[(8+i%7)*60+5*j*(i%4+1) for j in range(4)]
            k=(i+g)%4
            listing="，".join(f"{name}{clock(t)}" for name,t in zip(route,times))
            if g==3:
                text=f"游览车的到站表为{listing}。{clock(times[k])}到哪一站？"
                answer=route[k]
                note=f"这趟车从{route[0]}出发。找到第{k+1}个时间{clock(times[k])}，和它写在一起的是{answer}。读表时把地点和时间一一对应。"
            elif g==4:
                text=f"参观顺序为{listing}。{route[k]}安排在几点？"
                answer=clock(times[k])
                note=f"沿着地名找时间，{route[k]}排在第{k+1}，对应{answer}。"
            elif g==5:
                k=i%3+1
                text=f"游览安排为{listing}。刚离开{route[k-1]}，接下来去哪一站？"
                answer=route[k]
                note=f"按时刻从早到晚排列，{clock(times[k-1])}到{route[k-1]}之后，下一站是{clock(times[k])}到{route[k]}。"
            else:
                k=i%3
                text=f"校车按表行驶，依次到达{listing}。到{clock(times[k]+1)}为止，最近到过的是哪一站？"
                answer=route[k]
                note=f"{clock(times[k]+1)}在{clock(times[k])}和{clock(times[k+1])}之间，刚经过{route[k]}，还没到{route[k+1]}。"
            opts=list(map(clock,times)) if g==4 else route
            lesson(f"notice-{i}",g,life,"读懂行程",text,answer,[v for v in opts if v!=answer],note,"path:"+":".join(route))

            # Visual programming, following simple commands and checking output.
            steps=2+i%4
            jump=1+i//4
            initial=5+i
            if g==3:
                ans=initial+steps
                text=f"小车在第{initial}格，指令是“向前走1格”，执行{steps}次。向前时格号增加，最后在哪一格？"
                note=f"从{initial}开始，执行一次就加1。走完{steps}步后，格号是{ans}。"
                trail=list(range(initial,ans+1))
            elif g==4:
                ans=initial+steps*jump
                text=f"从第{initial}格开始，重复{steps}次“格号加{jump}”。最后是第几格？"
                note=f"每次增加{jump}，一共增加{steps*jump}。别忘了出发点已在第{initial}格。"
                trail=[initial+j*jump for j in range(steps+1)]
            elif g==5:
                ans=initial+steps*(jump-1)
                text=f"从第{initial}格开始，重复{steps}次“格号加{jump}，再减1”。最后在哪一格？"
                note=f"每轮两条指令都要执行，格号合计增加{jump-1}。做{steps}轮后停在第{ans}格。"
                trail=[initial+j*(jump-1) for j in range(steps+1)]
            else:
                ans=steps
                text=f"从第{initial}格开始，每轮格号增加{jump}，到达第{initial+steps*jump}格就停。共执行几轮？"
                note=f"目标格号比起点大{steps*jump}。每次增加{jump}，因此执行{steps*jump}÷{jump}＝{ans}轮。"
                trail=[initial+j*jump for j in range(steps+1)]
            lesson(f"loop-{i}",g,"信息科技","读懂重复指令",text,ans,nearby(ans),note,
                   "steps:"+":".join(map(str,trail)))

            # Directional bearings and scales without latitude calculations.
            if g==3:
                count=3+i//4
                meters=10*(1+i%4)
                ans=count*meters
                text=f"街区地图上，从{place}门口到小桥走{count}格，每格代表{meters}米。实际要走几米？"
                note=f"每走一格就是{meters}米。把{count}个{meters}相加，得{ans}米。"
            elif g==4:
                count=3+i//4
                meters=50*(1+i%4)
                ans=count
                text=f"导览图上每格表示{meters}米。到{place}的路长{count*meters}米，在图上要走几格？"
                note=f"把实际距离按每{meters}米一份分开，{count*meters}÷{meters}＝{count}。每份画成一格。"
            elif g==5:
                count=4+i%5
                meters=5*(1+i//5)
                ans=count*meters
                text=f"图上1厘米代表{meters}米。量出{place}门前的街道长{count}厘米，街道实际长几米？"
                note=f"纸上的{count}厘米里有{count}个1厘米，分别代表{meters}米。实际长度是{count}×{meters}＝{ans}米。"
            else:
                count=2+i%5
                meters=100*(2+i//5)
                ans=count*meters
                text=f"比例尺为1∶{meters*100}的地图上，{place}到车库的距离是{count}厘米。实际距离是几米？"
                note=f"图上1厘米代表{meters*100}厘米，也就是{meters}米。{count}厘米代表{count*meters}米。"
            lesson(f"map-{i}",g,"地理","读图与距离",text,ans,nearby(ans,step=1 if g==4 else meters),note,
                   "path:"+":".join((f"{count}格" if g<5 else f"{count}厘米",f"{count*meters}米")))

            # A miniature reading lesson about ordering a sentence, with
            # explicit clues for cause, place, time and action.
            roles=[days[i%7]+"下午",x,"在"+place+"门口","等"+y]
            what=["这件事发生在什么时候","谁在等人","等候的地点在哪里","句中的人正在做什么"][g-3]
            idx=g-3
            text=f"“{roles[0]}，{x}{roles[2]}{roles[3]}。”{what}？"
            note=[f"读到“{x}在{place}门口”前，先圈出“{roles[0]}”。它既写了星期几，也写了这一天的哪个时段。",
                  f"遮住“{roles[2]}”再读一遍，“{x}等{y}”。在等人的是{x}，被等的人是{y}。",
                  f"“{roles[2]}”告诉我们等候的地点，前面的{roles[0]}说的是时间。",
                  f"去掉“{roles[0]}”和“{roles[2]}”，句子可以读成“{x}等{y}”。这里写的动作是“{roles[3]}”。"][idx]
            opts=[roles[0],roles[1],place+"门口",roles[3]]
            if idx==1:
                opts=[x,y,z,w]
                idx=0
            if idx==2:
                opts=[place+"门口",route[0]+"门口",route[1]+"门口",route[2]+"门口"]
                idx=0
            if idx==0 and g==3:
                opts=[roles[0],days[(i+1)%7]+"下午",days[i%7]+"上午",days[(i+1)%7]+"上午"]
            if idx==3:
                opts=[roles[3],"寻找"+x,"送别"+y,"迎接"+x]
                idx=0
            lesson(f"read-{i}",g,"语文文学","提取关键信息",text,opts[idx],[v for v in opts if v!=opts[idx]],note,
                   "path:"+":".join(roles))


def finish_lessons(output):
    from lower_primary import revise_lower
    from upper_primary import revise_upper

    rows=json.loads(output.read_text("utf8"))
    revise_lower(rows)
    revise_upper(rows)
    add_lessons(rows)
    pictures = {
        "GK1-0001":"path:书页反射的光:眼睛:大脑认字",
        "GK1-0002":"path:铃声:耳朵:大脑辨认",
        "GK1-0080":"path:种子:发芽:小苗",
        "GK1-0111":"path:小水洼:水分蒸发:空气中的水蒸气",
        "GK2-0228":"path:长出小根:嫩芽出土:展开小叶",
        "GK2-0256":"path:水蒸气:碰到凉杯壁:小水滴",
        "GK2-0342":"path:阳光照在绿叶上:制造养分:豆苗生长",
        "GK3-0541":"path:铁栏杆:接触水和空气:红褐色铁锈",
        "GK3-0547":"path:盐水:水分蒸发:盐晶体",
        "GK3-0550":"path:水洼里的水:蒸发:水蒸气",
        "GK4-0646":"path:赤道 0°:北纬 30°:北纬 60°:北极 90°",
        "GK4-0649":"path:北极:赤道:南极",
        "GK5-0881":"path:78＋21＝99:100－99＝1:约 1 份",
        "GK5-0910":"path:叶片:水蒸气:遇冷形成水珠",
        "GK6-1062":"path:海水:蒸发:水蒸气进入大气",
        "GK6-1063":"path:水蒸气:遇冷凝结:小水滴",
        "GK6-1077":"path:地壳:地幔:地核",
        "GK6-1078":"path:地壳:地幔:地核",
        "GK6-1180":"fraction:3:4",
        "GK6-1187":"fraction:1:10",
        "GK6-1188":"fraction:2:4",
        "GK6-1189":"fraction:6:10",
        "PX2-caterpillar":"path:卵:幼虫:蛹:蝴蝶",
        "PX3-paper":"path:植物纤维:纸浆:铺平晾干:纸",
        "PX3-move":"path:选字:排版:印刷:拆开再用",
    }
    for q in rows:
        if q["id"] in pictures:
            q["diagram"]=pictures[q["id"]]
        if q["id"]=="GK1-0111":
            q["topic"]="天气与观察"
        if q["id"].startswith("GK6-") and 1181 <= int(q["id"][4:]) <= 1186:
            q["topic"]="图形与测量"
        if q["id"] in {"GK6-1178","GK6-1179","GK6-1180","GK6-1187","GK6-1188","GK6-1189"}:
            q["topic"]="比、分数与百分数"
        if q["topic"]=="化学与物理基础":
            q["topic"]="身边的物质与变化"

    rows.sort(key=lambda q:q["grade"])
    validate(rows)
    output.write_text(json.dumps(rows,ensure_ascii=False,indent=2)+"\n","utf8")
    return rows


def validate(rows):
    for field in ("id","question","explanation"):
        repeated = [k for k,c in Counter(q[field].strip() for q in rows).items() if c>1]
        if repeated:
            raise ValueError(f"Duplicate {field}: {repeated[:5]}")
    assert len(rows)==3000 and sum(bool(q.get("family")) for q in rows)==1480
    assert set(q["grade"] for q in rows)==set(range(1,7))
    assert sum(bool(q.get("extension")) for q in rows)<=len(rows)//50
    for q in rows:
        opts=[s.strip() for s in q["options"]]
        assert len(opts)==len(set(opts))==4 and all(opts) and opts.count(q["answer"])==1,q["id"]
        note=q["explanation"].strip()
        assert len(note)>=12 and note!=q["question"] and note!=q["answer"],q["id"]
        assert not any(s in note for s in ("对应的正确答案是","由原判断题转换","原问题的答案是","家长提供的")),q["id"]
        if q.get("diagram"):
            key,*data=q["diagram"].split(":")
            assert len(data)>=2 and all(data),q["id"]
            if key=="path":
                continue
            vals=list(map(int,data))
            assert min(vals)>=0 and key in {"fraction","bar","clock","dots","grid","steps","chart"},q["id"]
            if key=="fraction":
                assert 0<vals[0]<=vals[1]
            if key=="clock":
                assert 0<=vals[0]<vals[1]<1440
            if key=="chart":
                # LessonExplanation labels each bar as day 1, 2, 3.
                assert len(vals)==3 and "三天" in q["question"],q["id"]
                if q.get("family")=="sport":
                    expected={2:sum(vals),3:max(vals)-min(vals),4:vals[-1]}
                    assert int(q["answer"])==expected[q["grade"]],q["id"]
            if q.get("family")=="step":
                assert key=="steps" and len(set(b-a for a,b in zip(vals,vals[1:])))==1,q["id"]
                hole=vals.index(int(q["answer"]))
                shown=["□" if i==hole else str(n) for i,n in enumerate(vals)]
                assert "、".join(shown) in q["question"],q["id"]
                assert any(note.startswith(f"从{a}到{b}，") for a,b in zip(shown,shown[1:])
                           if "□" not in (a,b)),q["id"]
    print("PRIMARY_LESSONS_OK",len(rows),"illustrated",sum(bool(q.get("diagram")) for q in rows),
          "extra",sum(bool(q.get("extension")) for q in rows))
