import re,sys
t=open('/tmp/u.xml').read()
m=re.search(r'text="'+('' if len(sys.argv[1])<10 else '[^"]*')+re.escape(sys.argv[1])+('' if len(sys.argv[1])<10 else '[^"]*')+r'"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',t)
print(f"{(int(m[1])+int(m[3]))//2} {(int(m[2])+int(m[4]))//2}" if m else "1 1")
