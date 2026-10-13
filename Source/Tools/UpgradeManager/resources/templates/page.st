page(script, content, managerVersion) ::= <<
<!DOCTYPE html>
<html>
	<head>
		<title>openEQUELLA Manager</title>

		<link rel="stylesheet" type="text/css" href="/vendor/jquery-ui/dist/themes/smoothness/jquery-ui.min.css" />
		<link rel="stylesheet" type="text/css" href="/application.css" />

		<script type="text/javascript" src="/vendor/jquery/dist/jquery.min.js"></script>
		<script type="text/javascript" src="/vendor/jquery-ui/dist/jquery-ui.min.js"></script>

		<script type="text/javascript">
		$script$
		</script>
	</head>
	<body>
		<div id="title">
			<h1>openEQUELLA Manager</h1>
		</div>
		<div id="content">
			$content$
        </div>
        <div id="footer">
        	openEQUELLA Manager $managerVersion$
        </div>
	</body>
</html>
>>
